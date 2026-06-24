package com.mockboard.admin;

import com.mockboard.admin.dto.GlobalSettingsResponse;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GlobalSettingsApiTest {

    private static int mockPort;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:h2:mem:gs-"
                        + UUID.randomUUID()
                        + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
    }

    @Value("${local.server.port}")
    int port;

    private final RestClient client = RestClient.create();

    private String settingsUrl() {
        return "http://localhost:" + port + "/api/settings";
    }

    @Test
    @Order(1)
    void getReturnsEmptySettingsInitially() {
        ResponseEntity<GlobalSettingsResponse> response =
                client.get().uri(settingsUrl()).retrieve().toEntity(GlobalSettingsResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().fallbackStatus()).isNull();
        assertThat(response.getBody().fallbackBody()).isNull();
        assertThat(response.getBody().fallbackContentType()).isNull();
    }

    @Test
    @Order(2)
    void putCreatesAndUpdatesSingletonRow() {
        UpdateGlobalSettingsRequest first =
                new UpdateGlobalSettingsRequest(418, "{\"msg\":\"teapot\"}", "application/json");
        ResponseEntity<GlobalSettingsResponse> created =
                client.put().uri(settingsUrl()).body(first).retrieve().toEntity(GlobalSettingsResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().fallbackStatus()).isEqualTo(418);
        assertThat(created.getBody().fallbackBody()).isEqualTo("{\"msg\":\"teapot\"}");

        UpdateGlobalSettingsRequest updated =
                new UpdateGlobalSettingsRequest(503, "{\"err\":\"down\"}", "application/json");
        ResponseEntity<GlobalSettingsResponse> saved =
                client.put().uri(settingsUrl()).body(updated).retrieve().toEntity(GlobalSettingsResponse.class);

        assertThat(saved.getBody()).isNotNull();
        assertThat(saved.getBody().fallbackStatus()).isEqualTo(503);
        assertThat(saved.getBody().fallbackBody()).isEqualTo("{\"err\":\"down\"}");
    }

    @Test
    @Order(3)
    void putRejectsInvalidStatus() {
        UpdateGlobalSettingsRequest invalid = new UpdateGlobalSettingsRequest(999, "{}", "application/json");

        HttpStatusCode status = client.put().uri(settingsUrl()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Order(4)
    void settingsSaveTriggersRebuildAndAffectsMockDispatch() {
        UpdateGlobalSettingsRequest settings =
                new UpdateGlobalSettingsRequest(503, "{\"global\":true}", "application/json");
        client.put().uri(settingsUrl()).body(settings).retrieve().toBodilessEntity();

        String path = "/settings-fallback-" + UUID.randomUUID();
        RestClient mockClient = RestClient.create("http://localhost:" + mockPort);
        String body = mockClient.get()
                .uri(path)
                .exchange((req, res) -> {
                    assertThat(res.getStatusCode().value()).isEqualTo(503);
                    return res.bodyTo(String.class);
                });

        assertThat(body).isEqualTo("{\"global\":true}");
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not allocate free port", ex);
        }
    }
}
