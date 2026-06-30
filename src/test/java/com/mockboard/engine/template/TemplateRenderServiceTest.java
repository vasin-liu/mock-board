package com.mockboard.engine.template;

import com.github.jknack.handlebars.Handlebars;
import com.mockboard.engine.template.helper.FakerHelper;
import com.mockboard.engine.template.helper.RequestHelpers;
import com.mockboard.engine.template.helper.TimeHelpers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemplateRenderServiceTest {

    private TemplateRenderService service;

    @BeforeEach
    void setUp() {
        Handlebars handlebars = new Handlebars();
        handlebars.registerHelper("queryParam", RequestHelpers.queryParam());
        handlebars.registerHelper("faker", FakerHelper.faker());
        handlebars.registerHelper("now", TimeHelpers.now());
        handlebars.registerHelper("uuid", TimeHelpers.uuid());
        service = new TemplateRenderService(handlebars);
    }

    @Test
    void validateCompile_rejectsBlockHelpers() {
        UUID branchId = UUID.randomUUID();
        assertThatThrownBy(() -> service.validateCompile(branchId.toString(), "{{#if x}}y{{/if}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("branchId=" + branchId);
    }

    @Test
    void validateCompile_acceptsSimpleTemplate() {
        service.validateCompile(UUID.randomUUID().toString(), "{\"id\":\"{{queryParam 'id'}}\"}");
    }

    @Test
    void cacheHit_returnsSameCompiledTemplate() {
        UUID endpointId = UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        String source = "hello";
        var ctx = TemplateContext.of(
                com.mockboard.engine.matching.MatchRequest.ofPathOnly("GET", "/x"), java.util.Map.of());

        String first = service.render(endpointId, 1L, branchId, source, ctx);
        String second = service.render(endpointId, 1L, branchId, source, ctx);
        assertThat(first).isEqualTo("hello");
        assertThat(second).isEqualTo("hello");
    }

    @Test
    void renderQueryParamFromContext() {
        var matchRequest =
                new com.mockboard.engine.matching.MatchRequest(
                        "GET", "/x", java.util.Map.of("id", java.util.List.of("42")), java.util.Map.of(), null);
        var ctx = TemplateContext.of(matchRequest, java.util.Map.of());
        String out =
                service.render(
                        UUID.randomUUID(), 1L, "b", "{{queryParam 'id'}}", ctx);
        assertThat(out).isEqualTo("42");
    }

    @Test
    void invalidateForEndpoints_clearsCache() {
        UUID endpointId = UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        var ctx = TemplateContext.of(
                com.mockboard.engine.matching.MatchRequest.ofPathOnly("GET", "/x"), java.util.Map.of());
        service.render(endpointId, 1L, branchId, "v1", ctx);
        service.invalidateForEndpoints(java.util.List.of(endpointId));
        service.invalidateAll();
        assertThat(service.render(endpointId, 2L, branchId, "v2", ctx)).isEqualTo("v2");
    }

    @Test
    void renderTimeout_throwsTemplateRenderException() {
        Handlebars slowHandlebars = new Handlebars();
        slowHandlebars.registerHelper(
                "slow",
                (context, options) -> {
                    try {
                        Thread.sleep(2_000);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                    return "done";
                });
        TemplateRenderService slowService = new TemplateRenderService(slowHandlebars);
        var ctx = TemplateContext.of(
                com.mockboard.engine.matching.MatchRequest.ofPathOnly("GET", "/x"), java.util.Map.of());

        assertThatThrownBy(
                        () -> slowService.render(UUID.randomUUID(), 1L, "b", "{{slow}}", ctx))
                .isInstanceOf(TemplateRenderException.class)
                .hasMessageContaining("timeout");
    }

    @Test
    void validateCompile_rejectsDisallowedFakerProvider() {
        UUID branchId = UUID.randomUUID();
        assertThatThrownBy(
                        () -> service.validateCompile(
                                branchId.toString(), "{\"x\":\"{{faker 'evil.hack'}}\"}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("branchId=" + branchId)
                .hasMessageContaining("not allowed");
    }
}
