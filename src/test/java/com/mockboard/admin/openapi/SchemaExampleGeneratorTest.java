package com.mockboard.admin.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.NumberSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link SchemaExampleGenerator} (OAS-02 / RESEARCH schema→placeholder rules).
 */
class SchemaExampleGeneratorTest {

    private SchemaExampleGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new SchemaExampleGenerator();
    }

    @Test
    void prefersExample() {
        MediaType mediaType = new MediaType();
        mediaType.setExample(Map.of("name", "Fluffy"));
        Schema<?> schema = new ObjectSchema().addProperty("name", new StringSchema());
        mediaType.setSchema(schema);

        String json = generator.fromMediaType(mediaType, Map.of());

        assertThat(json).isEqualTo("{\"name\":\"Fluffy\"}");
    }

    @Test
    void prefersExamplesMap() {
        MediaType mediaType = new MediaType();
        Example first = new Example();
        first.setValue(Map.of("id", 1));
        Example second = new Example();
        second.setValue(Map.of("id", 99));
        Map<String, Example> examples = new LinkedHashMap<>();
        examples.put("sample", first);
        examples.put("other", second);
        mediaType.setExamples(examples);
        mediaType.setSchema(new ObjectSchema().addProperty("id", new IntegerSchema()));

        String json = generator.fromMediaType(mediaType, Map.of());

        assertThat(json).isEqualTo("{\"id\":1}");
    }

    @Test
    void cycleYieldsStablePlaceholder() {
        Schema<?> node = new ObjectSchema();
        node.addProperty("self", new Schema<>().$ref("#/components/schemas/Node"));
        Map<String, Schema> schemas = Map.of("Node", node);

        String json = generator.generate(new Schema<>().$ref("#/components/schemas/Node"), schemas);

        assertThat(json).isEqualTo("{\"self\":null}");
    }

    @Test
    void depthLimitStopsNesting() {
        Map<String, Schema> schemas = new LinkedHashMap<>();
        for (int i = 0; i < 10; i++) {
            Schema<?> level = new ObjectSchema();
            String next = "L" + (i + 1);
            if (i < 9) {
                level.addProperty("n", new Schema<>().$ref("#/components/schemas/" + next));
            } else {
                level.addProperty("n", new StringSchema());
            }
            schemas.put("L" + i, level);
        }

        String json = generator.generate(new Schema<>().$ref("#/components/schemas/L0"), schemas);

        // Depth 8: L0..L7 resolved; L8 would be depth 9 → null (max depth 8)
        assertThat(json).contains("null");
        assertThat(json).doesNotContain("\"\"");
    }

    @Test
    void objectArrayAdditionalPropertiesDeterministic() {
        Schema<?> obj = new ObjectSchema()
                .addProperty("name", new StringSchema())
                .addProperty("tags", new ArraySchema().items(new StringSchema()));
        obj.setAdditionalProperties(new IntegerSchema());

        String json = generator.generate(obj, Map.of());

        assertThat(json).isEqualTo("{\"name\":\"\",\"tags\":[\"\"],\"additionalProp1\":0}");
    }

    @Test
    void additionalPropertiesTrueOmitsExtras() {
        Schema<?> obj = new ObjectSchema().addProperty("name", new StringSchema());
        obj.setAdditionalProperties(Boolean.TRUE);

        String json = generator.generate(obj, Map.of());

        assertThat(json).isEqualTo("{\"name\":\"\"}");
    }

    @Test
    void enumFirst() {
        StringSchema schema = new StringSchema();
        schema.setEnum(List.of("alpha", "beta"));

        String json = generator.generate(schema, Map.of());

        assertThat(json).isEqualTo("\"alpha\"");
    }

    @Test
    void allOfMergeLaterWins() {
        Schema<?> first = new ObjectSchema().addProperty("a", new StringSchema()).addProperty("b", new IntegerSchema());
        Schema<?> second = new ObjectSchema().addProperty("b", new BooleanSchema());
        Schema<?> allOf = new Schema<>();
        allOf.setAllOf(List.of(first, second));

        String json = generator.generate(allOf, Map.of());

        assertThat(json).isEqualTo("{\"a\":\"\",\"b\":false}");
    }

    @Test
    void oneOfFirst() {
        Schema<?> first = new ObjectSchema().addProperty("kind", new StringSchema());
        Schema<?> second = new IntegerSchema();
        Schema<?> oneOf = new Schema<>();
        oneOf.setOneOf(List.of(first, second));

        String json = generator.generate(oneOf, Map.of());

        assertThat(json).isEqualTo("{\"kind\":\"\"}");
    }

    @Test
    void compactJsonAndFormatHints() {
        Schema<?> obj = new ObjectSchema()
                .addProperty("id", new StringSchema().format("uuid"))
                .addProperty("when", new StringSchema().format("date-time"))
                .addProperty("email", new StringSchema().format("email"))
                .addProperty("n", new NumberSchema())
                .addProperty("ok", new BooleanSchema());

        String json = generator.generate(obj, Map.of());

        assertThat(json)
                .isEqualTo(
                        "{\"id\":\"00000000-0000-4000-8000-000000000000\","
                                + "\"when\":\"2020-01-01T00:00:00Z\","
                                + "\"email\":\"user@example.com\","
                                + "\"n\":0.0,"
                                + "\"ok\":false}");
        assertThat(json).doesNotContain("\n");
    }

    @Test
    void fromApiResponsePrefersApplicationJson() {
        ApiResponse response = new ApiResponse();
        MediaType text = new MediaType();
        text.setExample("plain");
        MediaType jsonMt = new MediaType();
        jsonMt.setExample(Map.of("ok", true));
        response.setContent(
                new io.swagger.v3.oas.models.media.Content()
                        .addMediaType("text/plain", text)
                        .addMediaType("application/json", jsonMt));

        String body = generator.fromApiResponse(response, Map.of());

        assertThat(body).isEqualTo("{\"ok\":true}");
    }

    @Test
    void nonJsonMediaTypeMayYieldEmptyBody() {
        ApiResponse response = new ApiResponse();
        MediaType text = new MediaType();
        Schema<?> schema = new StringSchema();
        text.setSchema(schema);
        response.setContent(
                new io.swagger.v3.oas.models.media.Content().addMediaType("text/plain", text));

        SchemaExampleGenerator.MediaBody result = generator.bodyFromApiResponse(response, Map.of());

        assertThat(result.contentType()).isEqualTo("text/plain");
        assertThat(result.body()).isEqualTo("");
    }
}
