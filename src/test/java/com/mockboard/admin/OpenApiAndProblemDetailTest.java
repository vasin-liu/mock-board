package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-06: ProblemDetail error contract + springdoc OpenAPI/Swagger UI reachability over a real HTTP
 * stack (RANDOM_PORT + RestClient).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiAndProblemDetailTest {

    @Value("${local.server.port}")
    int port;

    private final RestClient client = RestClient.create();

    private String base() {
        return "http://localhost:" + port;
    }

    @Test
    void unknownEndpointReturnsProblemDetail404() {
        ResponseEntity<String> response = client.get()
                .uri(base() + "/api/endpoints/" + UUID.randomUUID())
                .accept(MediaType.APPLICATION_PROBLEM_JSON)
                .exchange((req, res) -> ResponseEntity
                        .status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().toString())
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        String body = response.getBody();
        assertThat(body).contains("\"status\":404");
        assertThat(body).contains("\"title\"");
        assertThat(body).doesNotContain("stackTrace", "trace", "java.lang.");
    }

    @Test
    void invalidCreateReturnsProblemDetail400() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "", "/missing-method", new MockConfig("x"), null, null);

        ResponseEntity<String> response = client.post()
                .uri(base() + "/api/endpoints")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_PROBLEM_JSON)
                .body(invalid)
                .exchange((req, res) -> ResponseEntity
                        .status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().toString())
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        String body = response.getBody();
        assertThat(body).contains("\"status\":400");
        assertThat(body).contains("\"title\"");
        assertThat(body).doesNotContain("stackTrace", "trace", "java.lang.");
    }

    @Test
    void apiDocsDescribeEndpoints() {
        ResponseEntity<String> response = client.get()
                .uri(base() + "/v3/api-docs")
                .retrieve()
                .toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"openapi\"");
        assertThat(response.getBody()).contains("/api/endpoints");
    }

    @Test
    void swaggerUiIsReachable() {
        HttpStatusCode status = client.get()
                .uri(base() + "/swagger-ui/index.html")
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status.is2xxSuccessful()).isTrue();
    }
}
