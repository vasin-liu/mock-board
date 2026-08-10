package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchLiveRequest;
import com.mockboard.admin.dto.TryMatchLiveResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Confirmed live-send: confirm/saved-only/timeout gates + loopback RestClient to the mock plane
 * (D-02, D-04, D-07, D-08, D-09).
 *
 * <p>Transport is always {@code http://127.0.0.1:{mock.port}} — never a client-supplied host.
 * Side effects (match → render → delay/fault → request_log) occur only via {@code MockDispatchFilter}.
 */
@Service
public class TryMatchLiveSender {

    /** Server hard cap for per-call timeoutMs (D-08). */
    public static final int HARD_CAP_TIMEOUT_MS = 30_000;

    /** Ephemeral live body preview budget (D-09); does not force snapshot-on. */
    public static final int BODY_PREVIEW_MAX_CHARS = 8192;

    /** Fixed SSRF-safe loopback host (D-07). */
    public static final String LOOPBACK_HOST = "127.0.0.1";

    private static final int CONNECT_TIMEOUT_MS = 2_000;

    private final int mockPort;
    private final int defaultTimeoutMs;

    public TryMatchLiveSender(
            @Value("${mock.port:8081}") int mockPort,
            @Value("${mock.try-match.live-timeout-ms:5000}") int defaultTimeoutMs) {
        this.mockPort = mockPort;
        this.defaultTimeoutMs = defaultTimeoutMs > 0 ? Math.min(defaultTimeoutMs, HARD_CAP_TIMEOUT_MS) : 5000;
    }

    /**
     * Enforce confirm + sample validity + timeout clamp, then loopback to mock plane.
     *
     * @throws IllegalArgumentException when confirm is missing/false or sample is invalid (→ 400)
     */
    public TryMatchLiveResponse send(TryMatchLiveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("真发需要 confirm=true 确认副作用");
        }
        if (!Boolean.TRUE.equals(request.confirm())) {
            throw new IllegalArgumentException("真发需要 confirm=true 确认副作用");
        }

        TryMatchRequest.Sample sample = request.sample();
        if (sample == null) {
            throw new IllegalArgumentException("真发样本缺少 method 或 path");
        }
        String method = sample.method();
        String path = sample.path();
        if (method == null || method.isBlank() || path == null || path.isBlank()) {
            throw new IllegalArgumentException("真发样本缺少 method 或 path");
        }

        int timeoutMs = effectiveTimeoutMs(request.timeoutMs());
        RestClient client = buildLoopbackClient(timeoutMs);
        URI target = buildLoopbackUri(sample);
        HttpMethod httpMethod = HttpMethod.valueOf(method.trim().toUpperCase(Locale.ROOT));

        long started = System.nanoTime();
        try {
            RestClient.RequestBodySpec spec =
                    client.method(httpMethod)
                            .uri(target)
                            .headers(headers -> applySampleHeaders(headers, sample));
            // D-10: parts present → real multipart entity; never string body as fake multipart
            if (hasMultipartParts(sample)) {
                MultiValueMap<String, Object> form = toMultipartForm(sample.parts());
                spec = spec.contentType(MediaType.MULTIPART_FORM_DATA).body(form);
            } else if (sample.body() != null) {
                spec = spec.body(sample.body());
            }
            return spec.exchange((req, res) -> {
                long durationMs = Duration.ofNanos(System.nanoTime() - started).toMillis();
                String contentType = null;
                MediaType mediaType = res.getHeaders().getContentType();
                if (mediaType != null) {
                    contentType = mediaType.toString();
                }
                String rawBody = res.bodyTo(String.class);
                return new TryMatchLiveResponse(
                        res.getStatusCode().value(),
                        contentType,
                        truncateBodyPreview(rawBody),
                        durationMs,
                        null,
                        List.of());
            });
        } catch (ResourceAccessException ex) {
            long durationMs = Duration.ofNanos(System.nanoTime() - started).toMillis();
            List<String> warnings = new ArrayList<>();
            warnings.add("真发等待超时或连接中断（mock 面可能仍在处理并写日志）");
            String detail = ex.getMostSpecificCause() != null
                    ? ex.getMostSpecificCause().getMessage()
                    : ex.getMessage();
            if (detail != null && !detail.isBlank()) {
                warnings.add(detail);
            }
            return new TryMatchLiveResponse(0, null, null, durationMs, null, warnings);
        }
    }

    /**
     * Saved-registry-only gate (D-04): reject unsaved-panel payload keys and evaluate
     * {@code scope=draft} at the same rigor as {@code Boolean.TRUE.equals(confirm)}.
     *
     * <p>Typed {@link TryMatchLiveRequest} also uses {@code ignoreUnknown=false}; this method
     * covers explicit Map/JsonNode envelopes used by unit gates and any pre-bind checks.
     */
    public void validateSavedOnly(JsonNode body) {
        if (body == null || body.isNull() || !body.isObject()) {
            return;
        }
        if (body.has("draft") && !body.get("draft").isNull()) {
            throw new IllegalArgumentException("真发仅支持已保存配置，不能使用草稿");
        }
        if (body.has("scope")) {
            JsonNode scopeNode = body.get("scope");
            if (scopeNode != null && !scopeNode.isNull()) {
                String scope = scopeNode.asString();
                if (scope != null && "draft".equalsIgnoreCase(scope.trim())) {
                    throw new IllegalArgumentException("真发仅支持已保存配置，不能使用草稿");
                }
            }
        }
    }

    /**
     * Effective wait: absent/negative → configured default; values above 30000 clamped (D-08).
     */
    public int effectiveTimeoutMs(Integer timeoutMs) {
        if (timeoutMs == null || timeoutMs < 1) {
            return defaultTimeoutMs;
        }
        return Math.min(timeoutMs, HARD_CAP_TIMEOUT_MS);
    }

    /** Loopback mock port from config (D-07). */
    public int mockPort() {
        return mockPort;
    }

    /** Configured default when request omits timeoutMs (D-08). */
    public int defaultTimeoutMs() {
        return defaultTimeoutMs;
    }

    /** Fixed loopback base URL — host never from client (D-07). */
    String loopbackBaseUrl() {
        return "http://" + LOOPBACK_HOST + ":" + mockPort;
    }

    /** Truncate ephemeral preview for live response echo (D-09). */
    static String truncateBodyPreview(String body) {
        if (body == null) {
            return null;
        }
        if (body.length() <= BODY_PREVIEW_MAX_CHARS) {
            return body;
        }
        return body.substring(0, BODY_PREVIEW_MAX_CHARS);
    }

    URI buildLoopbackUri(TryMatchRequest.Sample sample) {
        UriComponentsBuilder builder =
                UriComponentsBuilder.fromUriString(loopbackBaseUrl()).path(normalizePath(sample.path()));
        Map<String, List<String>> query = sample.query();
        if (query != null) {
            for (Map.Entry<String, List<String>> entry : query.entrySet()) {
                String name = entry.getKey();
                List<String> values = entry.getValue();
                if (name == null || values == null) {
                    continue;
                }
                for (String value : values) {
                    builder.queryParam(name, value != null ? value : "");
                }
            }
        }
        return builder.build(true).toUri();
    }

    RestClient buildLoopbackClient(int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(CONNECT_TIMEOUT_MS));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return RestClient.builder().baseUrl(loopbackBaseUrl()).requestFactory(factory).build();
    }

    private static void applySampleHeaders(
            org.springframework.http.HttpHeaders headers, TryMatchRequest.Sample sample) {
        Map<String, String> sampleHeaders = sample.headers();
        if (sampleHeaders == null || sampleHeaders.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : sampleHeaders.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                // When sending multipart, RestClient sets Content-Type + boundary after this;
                // skip sample CT so a bare multipart/form-data does not block boundary injection.
                if (hasMultipartParts(sample)
                        && "Content-Type".equalsIgnoreCase(entry.getKey())) {
                    continue;
                }
                headers.set(entry.getKey(), entry.getValue());
            }
        }
    }

    /** True when {@code sample.parts} is non-null and non-empty (D-10 multipart live path). */
    static boolean hasMultipartParts(TryMatchRequest.Sample sample) {
        return sample != null && sample.parts() != null && !sample.parts().isEmpty();
    }

    /**
     * Build MultipartDispatchIT-style form: text parts as String; file parts as
     * {@link ByteArrayResource} with {@code getFilename()} = submittedFilename (default {@code file}).
     * Blank part names are skipped. Never returns a string body stand-in.
     */
    static MultiValueMap<String, Object> toMultipartForm(List<TryMatchRequest.SamplePart> parts) {
        LinkedMultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        if (parts == null) {
            return form;
        }
        for (TryMatchRequest.SamplePart part : parts) {
            if (part == null || part.name() == null || part.name().isBlank()) {
                continue;
            }
            if (part.file()) {
                byte[] bytes =
                        part.textValue() != null
                                ? part.textValue().getBytes(StandardCharsets.UTF_8)
                                : new byte[0];
                String filename =
                        part.submittedFilename() != null && !part.submittedFilename().isBlank()
                                ? part.submittedFilename()
                                : "file";
                form.add(
                        part.name(),
                        new ByteArrayResource(bytes) {
                            @Override
                            public String getFilename() {
                                return filename;
                            }
                        });
            } else {
                form.add(part.name(), part.textValue() != null ? part.textValue() : "");
            }
        }
        return form;
    }

    private static String normalizePath(String path) {
        if (path.startsWith("/")) {
            return path;
        }
        return "/" + path;
    }
}
