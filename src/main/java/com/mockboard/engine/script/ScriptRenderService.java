package com.mockboard.engine.script;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import jakarta.annotation.PreDestroy;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Source;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Compiles and executes branch response scripts with version-keyed Caffeine cache (D-34/D-35).
 *
 * <p>User script source should contain a {@code return} statement only — the engine wraps it in a
 * strict IIFE before evaluation. Scripts run on a dedicated {@code script-executor} platform thread
 * pool with configurable timeout and output cap (D-30–D-33).
 */
@Component
public class ScriptRenderService {

    private final GraalJsContextFactory graalJsContextFactory;
    private final ScriptStaticScanner staticScanner;
    private final ObjectMapper objectMapper;
    private final ScriptBindings scriptBindings = new ScriptBindings();
    private final Cache<String, Source> compileCache = Caffeine.newBuilder().maximumSize(10_000).build();
    private final ExecutorService scriptExecutor;
    private final int timeoutMs;
    private final int maxOutputBytes;

    public ScriptRenderService(
            GraalJsContextFactory graalJsContextFactory,
            ScriptStaticScanner staticScanner,
            ObjectMapper objectMapper,
            @Value("${mock.script.timeout-ms:1000}") int timeoutMs,
            @Value("${mock.script.pool-size:4}") int poolSize,
            @Value("${mock.script.max-output-bytes:1048576}") int maxOutputBytes) {
        this.graalJsContextFactory = graalJsContextFactory;
        this.staticScanner = staticScanner;
        this.objectMapper = objectMapper;
        this.timeoutMs = timeoutMs;
        this.maxOutputBytes = maxOutputBytes;
        this.scriptExecutor = newScriptExecutor(poolSize);
    }

    public void validateCompile(String branchId, String scriptSource) {
        if (scriptSource == null || scriptSource.isBlank()) {
            return;
        }
        try {
            staticScanner.scan(scriptSource);
            Source source =
                    Source.newBuilder("js", wrapScript(scriptSource), "validate-" + branchId).build();
            try (Context context = graalJsContextFactory.create()) {
                context.parse(source);
            }
        } catch (ScriptCompileException ex) {
            throw new IllegalArgumentException(
                    "branchId=" + branchId + " Script compile failed: " + ex.getMessage(), ex);
        } catch (IOException | PolyglotException ex) {
            throw new IllegalArgumentException(
                    "branchId=" + branchId + " Script compile failed: " + ex.getMessage(), ex);
        }
    }

    public ScriptResult execute(
            UUID endpointId,
            long endpointVersion,
            String branchId,
            String scriptSource,
            MatchRequest matchRequest,
            MatchContext matchContext,
            boolean bodyTruncated,
            ScriptResultMapper.BranchDefaults branchDefaults) {
        if (scriptSource == null || scriptSource.isBlank()) {
            return new ScriptResult(
                    OptionalInt.empty(),
                    Map.of(),
                    new byte[0],
                    branchDefaults != null ? branchDefaults.contentType() : null);
        }

        String cacheKey = cacheKey(endpointId, branchId, scriptSource, endpointVersion);
        Source source =
                compileCache.get(
                        cacheKey,
                        key -> {
                            staticScanner.scan(scriptSource);
                            try {
                                return Source.newBuilder("js", wrapScript(scriptSource), cacheKey)
                                        .cached(true)
                                        .build();
                            } catch (IOException ex) {
                                throw new ScriptCompileException(
                                        "Script compile failed: " + ex.getMessage(), ex);
                            }
                        });

        ScriptRequestContext requestContext =
                ScriptRequestContext.of(
                        matchRequest,
                        matchContext != null ? matchContext.urlParams() : Map.of(),
                        matchContext,
                        bodyTruncated,
                        objectMapper);

        AtomicReference<Context> contextRef = new AtomicReference<>();
        Future<ScriptResult> future =
                scriptExecutor.submit(
                        () -> {
                            Context context = graalJsContextFactory.create();
                            contextRef.set(context);
                            try {
                                injectGlobals(context, requestContext);
                                var result = context.eval(source);
                                ScriptResult mapped =
                                        ScriptResultMapper.map(result, branchDefaults, objectMapper);
                                enforceOutputCap(mapped.bodyBytes());
                                return mapped;
                            } finally {
                                context.close();
                                contextRef.set(null);
                            }
                        });

        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            Context context = contextRef.get();
            if (context != null) {
                graalJsContextFactory.forceClose(context);
            }
            throw new ScriptRenderException(
                    "Script execution failed: timeout after " + timeoutMs + " ms", ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof ScriptRenderException sre) {
                throw sre;
            }
            if (cause instanceof ScriptCompileException sce) {
                throw new ScriptRenderException("Script execution failed: " + sce.getMessage(), sce);
            }
            if (cause instanceof PolyglotException pe) {
                throw new ScriptRenderException("Script execution failed: " + pe.getMessage(), pe);
            }
            throw new ScriptRenderException(
                    "Script execution failed: "
                            + (cause != null ? cause.getMessage() : ex.getMessage()),
                    ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ScriptRenderException("Script execution failed: interrupted", ex);
        }
    }

    public void invalidateForEndpoints(Collection<UUID> endpointIds) {
        if (endpointIds == null || endpointIds.isEmpty()) {
            return;
        }
        compileCache
                .asMap()
                .keySet()
                .removeIf(key -> endpointIds.stream().anyMatch(id -> key.startsWith(id + ":")));
    }

    /** Visible for unit tests. */
    String executorThreadNameForTest() throws Exception {
        return scriptExecutor.submit(() -> Thread.currentThread().getName()).get(1, TimeUnit.SECONDS);
    }

    /** Visible for unit tests. */
    void invalidateAll() {
        compileCache.invalidateAll();
    }

    @PreDestroy
    void shutdownExecutor() {
        scriptExecutor.shutdownNow();
    }

    private void injectGlobals(Context context, ScriptRequestContext requestContext) {
        context.eval("js", requestContext.buildPreludeScript());
        context.getBindings("js").putMember("__host", scriptBindings);
        context.eval(
                "js",
                """
                globalThis.uuid = () => __host.uuid();
                globalThis.now = () => __host.now();
                globalThis.faker = (path) => __host.faker(path);
                """);
    }

    private void enforceOutputCap(byte[] bodyBytes) {
        if (bodyBytes != null && bodyBytes.length > maxOutputBytes) {
            throw new ScriptRenderException(
                    "Script execution failed: output exceeds max size of " + maxOutputBytes + " bytes");
        }
    }

    private static ExecutorService newScriptExecutor(int poolSize) {
        return Executors.newFixedThreadPool(
                Math.max(1, poolSize),
                runnable -> {
                    Thread thread = new Thread(runnable, "script-executor");
                    thread.setDaemon(true);
                    return thread;
                });
    }

    static String wrapScript(String userScript) {
        return "(function () {\n  \"use strict\";\n" + userScript + "\n})();";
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
