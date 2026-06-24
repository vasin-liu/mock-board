package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the {@code /api/endpoints} admin slice over a real HTTP stack (RANDOM_PORT) so Bean
 * Validation, Jackson (de)serialization and the persistence seam are all exercised end-to-end.
 * RestClient is used instead of MockMvc/TestRestTemplate — Boot 4 relocated both autoconfig
 * modules, and a real-port client matches how 01-04's ProblemDetail responses will be observed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MockEndpointApiTest {

    @Value("${local.server.port}")
    int port;

    private final RestClient client = RestClient.create();

    private String base() {
        return "http://localhost:" + port + "/api/endpoints";
    }

    @Test
    void listReturnsFlywaySeed() {
        ResponseEntity<MockEndpointResponse[]> response =
                client.get().uri(base()).retrieve().toEntity(MockEndpointResponse[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .anyMatch(e -> e.method().equals("GET") && e.path().equals("/hello"));
    }

    @Test
    void postCreatesEndpointAndIncrementsCount() {
        int before = listEndpoints().length;

        // Unique path per run: the H2 file DB persists across runs, so a fixed path would
        // accumulate rows and skew the count assertion on repeated suite execution.
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(
                "POST", "/orders-" + UUID.randomUUID(), new MockConfig("created via api"), 3, true);
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().endpoint()).isNotNull();
        assertThat(created.getBody().endpoint().id()).isNotNull();
        assertThat(created.getHeaders().getLocation()).isNotNull();

        assertThat(listEndpoints().length).isEqualTo(before + 1);
    }

    @Test
    void postWithBlankMethodIsRejected() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "", "/missing-method", new MockConfig("x"), null, null);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void postPersistsBodyAndContentType() {
        String path = "/persist-" + UUID.randomUUID();
        MockConfig config = new MockConfig(null, "{\"ok\":true}", "application/json");
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("GET", path, config, null, true);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().endpoint().config().body()).isEqualTo("{\"ok\":true}");
        assertThat(created.getBody().endpoint().config().contentType()).isEqualTo("application/json");
    }

    @Test
    void duplicateMethodAndPathReturnsWarningHint() {
        String path = "/dup-warn-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("POST", path, new MockConfig("dup"), null, true);

        ResponseEntity<MockEndpointCreateResponse> first =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);
        ResponseEntity<MockEndpointCreateResponse> second =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(first.getBody().warnings().duplicateMethodPath()).isFalse();
        assertThat(second.getBody().warnings().duplicateMethodPath()).isTrue();
    }

    @Test
    void invalidPathPatternReturns400() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "GET", "/users/{unclosed", new MockConfig("bad"), null, true);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void listIncludesPathType() {
        String path = "/users/" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("GET", path, new MockConfig("typed"), null, true);
        client.post().uri(base()).body(request).retrieve().toBodilessEntity();

        MockEndpointResponse[] endpoints = listEndpoints();
        assertThat(endpoints).anyMatch(e -> path.equals(e.path()) && "EXACT".equals(e.pathType()));
    }

    @Test
    void paramPathTypeIsClassified() {
        String path = "/pets/{petId}-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("GET", path, new MockConfig("param"), null, true);
        client.post().uri(base()).body(request).retrieve().toBodilessEntity();

        MockEndpointResponse[] endpoints = listEndpoints();
        assertThat(endpoints).anyMatch(e -> path.equals(e.path()) && "PARAM".equals(e.pathType()));
    }

    @Test
    void duplicateMethodAndPathIsAllowed() {
        String path = "/dup-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("POST", path, new MockConfig("dup"), null, true);

        HttpStatusCode first = client.post().uri(base()).body(request)
                .exchange((req, res) -> res.getStatusCode());
        HttpStatusCode second = client.post().uri(base()).body(request)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(first).isEqualTo(HttpStatus.CREATED);
        assertThat(second).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void postWithAnyMethodIsAccepted() {
        String path = "/any-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("ANY", path, new MockConfig("any method"), null, true);

        HttpStatusCode status = client.post().uri(base()).body(request)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void postWithInvalidMethodIsRejected() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "FETCH", "/invalid-method", new MockConfig("x"), null, null);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void postWithInvalidContentTypeIsRejected() {
        MockConfig badConfig = new MockConfig(null, "{}", "application/json\r\nX: y");
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "GET", "/bad-ct-" + UUID.randomUUID(), badConfig, null, null);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getUnknownIdDoesNotReturnOk() {
        HttpStatusCode status = client.get().uri(base() + "/" + UUID.randomUUID())
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status.is2xxSuccessful()).isFalse();
    }

    private MockEndpointResponse[] listEndpoints() {
        return client.get().uri(base()).retrieve().toEntity(MockEndpointResponse[].class).getBody();
    }
}
