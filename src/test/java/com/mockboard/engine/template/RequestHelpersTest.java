package com.mockboard.engine.template;

import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.engine.matching.MatchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RequestHelpersTest {

    @ParameterizedTest
    @CsvSource({
        "GET, /api/foo, GET",
        "POST, /bar, POST"
    })
    void methodAndPath(String method, String path, String expectedMethod) {
        TemplateContext ctx = context(method, path, "{}", Map.of(), Map.of());
        assertThat(ctx.method()).isEqualTo(expectedMethod);
        assertThat(ctx.path()).isEqualTo(path);
    }

    @ParameterizedTest
    @CsvSource({
        "id, 42, 42",
        "missing, , ''"
    })
    void queryParamFirst(String name, String value, String expected) {
        var query = value == null || value.isBlank() ? Map.<String, java.util.List<String>>of() : Map.of(name, java.util.List.of(value));
        TemplateContext ctx = context("GET", "/x", "{}", query, Map.of());
        if (expected.equals("''")) {
            assertThat(ctx.queryParamFirst(name)).isEmpty();
        } else {
            assertThat(ctx.queryParamFirst(name)).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "Authorization, Bearer x, Bearer x",
        "authorization, Bearer y, Bearer y"
    })
    void headerIgnoreCase(String headerName, String headerValue, String expected) {
        TemplateContext ctx = context("GET", "/x", "{}", Map.of(), Map.of(headerName.toLowerCase(), headerValue));
        assertThat(ctx.headerIgnoreCase(headerName)).isEqualTo(expected);
        assertThat(ctx.headerIgnoreCase(headerName.toUpperCase())).isEqualTo(expected);
    }

    @Test
    void bodyJsonPath_extractsValue() {
        TemplateContext ctx = context("POST", "/x", "{\"user\":{\"id\":\"u1\"}}", Map.of(), Map.of());
        assertThat(ctx.bodyJsonPath("$.user.id")).isEqualTo("u1");
    }

    @Test
    void bodyJsonPath_missingReturnsEmpty() {
        TemplateContext ctx = context("POST", "/x", "{\"user\":{\"id\":\"u1\"}}", Map.of(), Map.of());
        assertThat(ctx.bodyJsonPath("$.missing")).isEmpty();
    }

    @Test
    void urlParam_readsCaptureMap() {
        TemplateContext ctx =
                TemplateContext.of(
                        com.mockboard.engine.matching.MatchRequest.ofPathOnly("GET", "/users/alice"),
                        Map.of("id", "alice"));
        assertThat(ctx.urlParam("id")).isEqualTo("alice");
        assertThat(ctx.urlParam("missing")).isEmpty();
    }

    private static TemplateContext context(
            String method,
            String path,
            String body,
            java.util.Map<String, java.util.List<String>> query,
            java.util.Map<String, String> headers) {
        var snapshot = new RequestBodyReader.BodySnapshot(body.getBytes(), body, "application/json");
        return TemplateContext.of(new MatchRequest(method, path, query, headers, snapshot), Map.of());
    }
}
