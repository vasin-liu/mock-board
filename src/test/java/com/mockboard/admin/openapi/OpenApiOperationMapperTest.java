package com.mockboard.admin.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.mockboard.admin.dto.openapi.OpenApiWarningItem;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockConfig.BodyMode;
import com.mockboard.domain.MockConfig.ResponseBranch;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.matching.PathType;
import io.swagger.parser.OpenAPIParser;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.parser.core.models.ParseOptions;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/**
 * Unit tests for {@link OpenApiOperationMapper} and {@link OpenApiUnsupportedScanner}
 * (OAS-02 / D-09..D-12 / OAS-05).
 */
class OpenApiOperationMapperTest {

    private OpenApiOperationMapper mapper;
    private OpenApiUnsupportedScanner scanner;

    @BeforeEach
    void setUp() {
        SchemaExampleGenerator generator = new SchemaExampleGenerator();
        mapper = new OpenApiOperationMapper(generator);
        scanner = new OpenApiUnsupportedScanner();
    }

    @Test
    void oneBranchPerStatusPrefer200Default() {
        Operation op = new Operation();
        ApiResponses responses = new ApiResponses();
        responses.addApiResponse("201", jsonResponse(Map.of("created", true)));
        responses.addApiResponse("200", jsonResponse(Map.of("ok", true)));
        responses.addApiResponse("404", jsonResponse(Map.of("error", "missing")));
        op.setResponses(responses);

        MockConfig config = mapper.mapOperation("GET", "/items", op, Map.of()).config();

        assertThat(config.responses()).hasSize(3);
        ResponseBranch defaultBranch =
                config.responses().stream().filter(ResponseBranch::isDefault).findFirst().orElseThrow();
        assertThat(defaultBranch.statusCode()).isEqualTo(200);
        assertThat(defaultBranch.name()).isEqualTo("200");
        assertThat(config.responses().stream().filter(ResponseBranch::isDefault).count()).isEqualTo(1);
    }

    @Test
    void bodyModeStatic() {
        Operation op = new Operation();
        ApiResponses responses = new ApiResponses();
        responses.addApiResponse("200", jsonResponse(Map.of("a", 1)));
        op.setResponses(responses);

        MockConfig config = mapper.mapOperation("GET", "/x", op, Map.of()).config();

        assertThat(config.responses())
                .isNotEmpty()
                .allSatisfy(b -> assertThat(b.bodyMode()).isEqualTo(BodyMode.STATIC));
        assertThat(config.responses())
                .allSatisfy(
                        b -> {
                            assertThat(b.queryRules()).isNull();
                            assertThat(b.headerRules()).isNull();
                            assertThat(b.bodyRule()).isNull();
                            assertThat(b.delayMs()).isNull();
                            assertThat(b.faultMode()).isNull();
                        });
    }

    @Test
    void pathParamsBraceFormIgnoreServers() {
        OpenAPI doc = new OpenAPI();
        doc.setServers(List.of(new Server().url("https://api.example.com/v1")));
        PathItem pathItem = new PathItem();
        Operation get = new Operation().operationId("getPetById");
        ApiResponses responses = new ApiResponses();
        responses.addApiResponse("200", jsonResponse(Map.of("id", 1)));
        get.setResponses(responses);
        pathItem.setGet(get);
        doc.path("/pets/{id}", pathItem);

        List<OpenApiOperationMapper.DraftEndpoint> drafts = mapper.mapAll(doc);

        assertThat(drafts).hasSize(1);
        assertThat(drafts.getFirst().method()).isEqualTo("GET");
        assertThat(drafts.getFirst().path()).isEqualTo("/pets/{id}");
        assertThat(PathPatternClassifier.classify(drafts.getFirst().path())).isEqualTo(PathType.PARAM);
        assertThat(drafts.getFirst().path()).doesNotContain("api.example.com");
        assertThat(drafts.getFirst().path()).doesNotContain("/v1");
    }

    @Test
    void untaggedMapsToUngrouped() {
        Operation tagged = new Operation().addTagsItem("pets");
        Operation untagged = new Operation();

        assertThat(OpenApiOperationMapper.groupingTags(tagged)).containsExactly("pets");
        assertThat(OpenApiOperationMapper.groupingTags(untagged))
                .containsExactly(OpenApiOperationMapper.UNGROUPED);
    }

    @Test
    void emptyResponsesFallback() {
        Operation op = new Operation();
        op.setResponses(null);

        MockConfig config = mapper.mapOperation("POST", "/empty", op, Map.of()).config();

        assertThat(config.responses()).hasSize(1);
        ResponseBranch branch = config.responses().getFirst();
        assertThat(branch.statusCode()).isEqualTo(200);
        assertThat(branch.isDefault()).isTrue();
        assertThat(branch.body()).isEqualTo("{}");
        assertThat(branch.contentType()).isEqualTo("application/json");
        assertThat(branch.bodyMode()).isEqualTo(BodyMode.STATIC);
    }

    @Test
    void onlyDefaultResponseMapsTo200NamedDefault() {
        Operation op = new Operation();
        ApiResponses responses = new ApiResponses();
        responses.addApiResponse("default", jsonResponse(Map.of("fallback", true)));
        op.setResponses(responses);

        MockConfig config = mapper.mapOperation("GET", "/d", op, Map.of()).config();

        assertThat(config.responses()).hasSize(1);
        ResponseBranch branch = config.responses().getFirst();
        assertThat(branch.name()).isEqualTo("default");
        assertThat(branch.statusCode()).isEqualTo(200);
        assertThat(branch.isDefault()).isTrue();
        assertThat(branch.body()).isEqualTo("{\"fallback\":true}");
    }

    @Test
    void unsupportedWarningsForCallbacksAndWebhooks() throws Exception {
        String yaml =
                new ClassPathResource("openapi/with-callbacks-webhooks.yaml")
                        .getContentAsString(StandardCharsets.UTF_8);
        ParseOptions options = new ParseOptions();
        options.setResolve(true);
        OpenAPI openAPI = new OpenAPIParser().readContents(yaml, null, options).getOpenAPI();

        List<OpenApiWarningItem> warnings = scanner.scan(openAPI);
        List<OpenApiOperationMapper.DraftEndpoint> drafts = mapper.mapAll(openAPI);

        assertThat(warnings).isNotEmpty();
        assertThat(warnings)
                .anyMatch(
                        w -> "callbacks".equals(w.kind())
                                || "webhooks".equals(w.kind())
                                || "非 HTTP".equals(w.kind()));
        assertThat(drafts).isNotEmpty();
        assertThat(drafts).anyMatch(d -> "POST".equals(d.method()) && "/subscribe".equals(d.path()));
    }

    @Test
    void nonHttpServerEmitsWarning() {
        OpenAPI doc = new OpenAPI();
        doc.setServers(List.of(new Server().url("wss://events.example.com/stream")));
        PathItem pathItem = new PathItem();
        Operation get = new Operation();
        ApiResponses responses = new ApiResponses();
        responses.addApiResponse("200", jsonResponse(Map.of()));
        get.setResponses(responses);
        pathItem.setGet(get);
        doc.path("/health", pathItem);

        List<OpenApiWarningItem> warnings = scanner.scan(doc);

        assertThat(warnings)
                .anyMatch(w -> "非 HTTP".equals(w.kind()) && w.location().contains("wss://"));
        assertThat(mapper.mapAll(doc)).hasSize(1);
    }

    private static ApiResponse jsonResponse(Object example) {
        MediaType mediaType = new MediaType();
        mediaType.setExample(example);
        mediaType.setSchema(new ObjectSchema().addProperty("x", new StringSchema()));
        ApiResponse response = new ApiResponse();
        response.setContent(new Content().addMediaType("application/json", mediaType));
        return response;
    }
}
