package com.mockboard.dispatch;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.GZIPInputStream;

/**
 * Bounded request-body reader for the mock dispatch plane (D-24/D-25/D-26).
 */
public class RequestBodyReader {

    private static final Logger log = LoggerFactory.getLogger(RequestBodyReader.class);

    private final int maxBytes;

    public RequestBodyReader(int maxBytes) {
        this.maxBytes = maxBytes;
    }

    public record BodySnapshot(byte[] rawBytes, String decodedText, String contentType) {}

    @Nullable
    public BodySnapshot read(HttpServletRequest request) throws IOException {
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return null;
        }

        byte[] raw = readBounded(request.getInputStream(), maxBytes);
        if (raw == null) {
            log.warn("Request body exceeded max size of {} bytes", maxBytes);
            return null;
        }

        String encoding = request.getHeader("Content-Encoding");
        byte[] decodedBytes = raw;
        if (encoding != null) {
            String normalizedEncoding = encoding.trim().toLowerCase(Locale.ROOT);
            if ("gzip".equals(normalizedEncoding) || "x-gzip".equals(normalizedEncoding)) {
                decodedBytes = gunzip(raw, maxBytes);
                if (decodedBytes == null) {
                    log.warn("Decompressed request body exceeded max size of {} bytes", maxBytes);
                    return null;
                }
            }
        }

        Charset charset = resolveCharset(contentType);
        String decodedText = new String(decodedBytes, charset);
        return new BodySnapshot(raw, decodedText, contentType);
    }

    @Nullable
    private static byte[] readBounded(InputStream input, int maxBytes) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(chunk)) != -1) {
            total += read;
            if (total > maxBytes) {
                return null;
            }
            buffer.write(chunk, 0, read);
        }
        return buffer.toByteArray();
    }

    @Nullable
    private static byte[] gunzip(byte[] compressed, int maxBytes) throws IOException {
        try (GZIPInputStream gzip = new GZIPInputStream(new java.io.ByteArrayInputStream(compressed));
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[8192];
            int total = 0;
            int read;
            while ((read = gzip.read(chunk)) != -1) {
                total += read;
                if (total > maxBytes) {
                    return null;
                }
                out.write(chunk, 0, read);
            }
            return out.toByteArray();
        }
    }

    private static Charset resolveCharset(@Nullable String contentType) {
        if (contentType == null) {
            return StandardCharsets.UTF_8;
        }
        for (String part : contentType.split(";")) {
            String trimmed = part.trim();
            if (trimmed.toLowerCase(Locale.ROOT).startsWith("charset=")) {
                String charsetName = trimmed.substring("charset=".length()).trim();
                try {
                    return Charset.forName(charsetName);
                } catch (Exception ignored) {
                    return StandardCharsets.UTF_8;
                }
            }
        }
        return StandardCharsets.UTF_8;
    }
}
