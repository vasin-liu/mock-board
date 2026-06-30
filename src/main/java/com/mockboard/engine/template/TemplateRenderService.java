package com.mockboard.engine.template;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.HandlebarsException;
import com.github.jknack.handlebars.Template;
import com.mockboard.engine.template.helper.FakerHelper;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.Collections;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compiles and renders branch response templates with version-keyed Caffeine cache (D-36/D-37).
 */
@Component
public class TemplateRenderService {

    private static final Pattern FAKER_INVOCATION =
            Pattern.compile("\\{\\{\\s*faker\\s+(?:'([^']+)'|\"([^\"]+)\")");

    private final Handlebars handlebars;
    private final Cache<String, Template> compileCache = Caffeine.newBuilder().maximumSize(10_000).build();
    private final ExecutorService renderExecutor =
            Executors.newFixedThreadPool(
                    Math.min(4, Runtime.getRuntime().availableProcessors()),
                    runnable -> {
                        Thread thread = new Thread(runnable, "template-render");
                        thread.setDaemon(true);
                        return thread;
                    });

    public TemplateRenderService(Handlebars handlebars) {
        this.handlebars = handlebars;
    }

    public void validateCompile(String branchId, String templateSource) {
        if (templateSource == null || templateSource.isBlank()) {
            return;
        }
        if (templateSource.contains("{{#") || templateSource.contains("{{>")) {
            throw new IllegalArgumentException(
                    "branchId=" + branchId + " Templates must not use block helpers or partials");
        }
        validateFakerPaths(branchId, templateSource);
        try {
            handlebars.compileInline(templateSource);
        } catch (IOException | HandlebarsException ex) {
            throw new IllegalArgumentException(
                    "branchId=" + branchId + " Template compile failed: " + ex.getMessage(), ex);
        }
    }

    public String render(
            UUID endpointId,
            long endpointVersion,
            String branchId,
            String templateSource,
            TemplateContext context) {
        if (templateSource == null) {
            return "";
        }
        String cacheKey = cacheKey(endpointId, branchId, templateSource, endpointVersion);
        Template template =
                compileCache.get(cacheKey, key -> compileInline(templateSource));
        Future<String> future =
                renderExecutor.submit(
                        () -> {
                            TemplateContextHolder.set(context);
                            try {
                                return template.apply(Collections.emptyMap());
                            } catch (IOException ex) {
                                throw new TemplateRenderException(
                                        "Template render failed: " + ex.getMessage(), ex);
                            } finally {
                                TemplateContextHolder.clear();
                            }
                        });
        try {
            return future.get(1, TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new TemplateRenderException("Template render failed: timeout after 1 second", ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof TemplateRenderException tre) {
                throw tre;
            }
            if (cause instanceof HandlebarsException hex) {
                throw new TemplateRenderException("Template render failed: " + hex.getMessage(), hex);
            }
            throw new TemplateRenderException(
                    "Template render failed: " + (cause != null ? cause.getMessage() : ex.getMessage()), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new TemplateRenderException("Template render failed: interrupted", ex);
        }
    }

    public void invalidateForEndpoints(Collection<UUID> endpointIds) {
        if (endpointIds == null || endpointIds.isEmpty()) {
            return;
        }
        compileCache.asMap().keySet().removeIf(key -> endpointIds.stream().anyMatch(id -> key.startsWith(id + ":")));
    }

    /** Visible for unit tests. */
    void invalidateAll() {
        compileCache.invalidateAll();
    }

    @PreDestroy
    void shutdownExecutor() {
        renderExecutor.shutdownNow();
    }

    private Template compileInline(String templateSource) {
        rejectForbiddenConstructs(templateSource);
        try {
            return handlebars.compileInline(templateSource);
        } catch (IOException ex) {
            throw new TemplateCompileException("Template compile failed: " + ex.getMessage(), ex);
        }
    }

    private static void rejectForbiddenConstructs(String templateSource) {
        if (templateSource.contains("{{#") || templateSource.contains("{{>")) {
            throw new TemplateCompileException(
                    "Templates must not use block helpers or partials (forbidden: {{# or {{>)");
        }
    }

    private static void validateFakerPaths(String branchId, String templateSource) {
        Matcher matcher = FAKER_INVOCATION.matcher(templateSource);
        while (matcher.find()) {
            String path = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (path == null || path.isBlank()) {
                continue;
            }
            String provider = path.split("\\.", 2)[0];
            if (!FakerHelper.WHITELISTED_PROVIDERS.contains(provider)) {
                throw new IllegalArgumentException(
                        "branchId=" + branchId + " Faker provider not allowed: " + provider);
            }
        }
    }

    private static String cacheKey(UUID endpointId, String branchId, String body, long version) {
        return endpointId + ":" + branchId + ":" + sha256(body) + ":" + version;
    }

    private static String sha256(String body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(body.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
