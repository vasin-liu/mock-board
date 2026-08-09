package com.mockboard.dispatch;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.zip.GZIPInputStream;

/**
 * Bounded request-body reader for the mock dispatch plane (D-24/D-25/D-26).
 * Multipart Content-Type uses servlet Parts under hard caps (D-01..D-06) — never returns null.
 */
public class RequestBodyReader {

    private static final Logger log = LoggerFactory.getLogger(RequestBodyReader.class);

    static final int DEFAULT_MULTIPART_MAX_PARTS = 32;
    static final int DEFAULT_MULTIPART_MAX_PART_BYTES = 65536;

    /** Stable overflow reason keys (Chinese-ready; BodyMatcher freezes copy in plan 04). */
    public static final String OVERFLOW_PART_COUNT = "PART_COUNT";
    public static final String OVERFLOW_PART_BYTES = "PART_BYTES";
    public static final String OVERFLOW_TOTAL_BYTES = "TOTAL_BYTES";
    public static final String OVERFLOW_PARSE_FAILURE = "PARSE_FAILURE";

    private final int maxBytes;
    private final int maxParts;
    private final int maxPartBytes;

    public RequestBodyReader(int maxBytes) {
        this(maxBytes, DEFAULT_MULTIPART_MAX_PARTS, DEFAULT_MULTIPART_MAX_PART_BYTES);
    }

    public RequestBodyReader(int maxBytes, int maxParts, int maxPartBytes) {
        this.maxBytes = maxBytes;
        this.maxParts = maxParts;
        this.maxPartBytes = maxPartBytes;
    }

    /**
     * Normalized body view shared by match / diagnose / snapshot.
     * Non-multipart: {@code multipartParts} empty, overflow false.
     * Multipart: Parts metadata (+ capped text); {@code decodedText} stays null (D-11).
     */
    public record BodySnapshot(
            byte[] rawBytes,
            String decodedText,
            String contentType,
            List<MultipartPartView> multipartParts,
            boolean multipartOverflow,
            String multipartOverflowReason) {

        /** Compact ctor for non-multipart call sites. */
        public BodySnapshot(byte[] rawBytes, String decodedText, String contentType) {
            this(rawBytes, decodedText, contentType, List.of(), false, null);
        }

        public record MultipartPartView(
                String name,
                boolean file,
                String submittedFilename,
                String textValue,
                boolean valueTruncated) {}
    }

    @Nullable
    public BodySnapshot read(HttpServletRequest request) throws IOException {
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return readMultipart(request, contentType);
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

    /**
     * D-01/D-02: Parts path only — never dual-read {@code getInputStream()}.
     * D-04/D-05/D-06: hard caps; file parts metadata-only; soft-miss overflow (never throw 500).
     */
    private BodySnapshot readMultipart(HttpServletRequest request, String contentType) {
        List<BodySnapshot.MultipartPartView> parts = new ArrayList<>();
        Collection<Part> servletParts;
        try {
            servletParts = request.getParts();
        } catch (IllegalStateException | ServletException | IOException ex) {
            log.warn("Multipart getParts failed: {}", ex.toString());
            return overflowSnapshot(contentType, parts, OVERFLOW_PARSE_FAILURE);
        }

        if (servletParts == null) {
            return overflowSnapshot(contentType, parts, OVERFLOW_PARSE_FAILURE);
        }

        if (servletParts.size() > maxParts) {
            // D-05: stop; keep nothing beyond cap — soft miss with part-count reason
            int kept = 0;
            for (Part part : servletParts) {
                if (kept >= maxParts) {
                    break;
                }
                BodySnapshot.MultipartPartView view = toPartView(part, /*enforceTextCap*/ false);
                if (view != null) {
                    parts.add(view);
                    kept++;
                }
            }
            return overflowSnapshot(contentType, parts, OVERFLOW_PART_COUNT);
        }

        long totalBytes = 0;
        for (Part part : servletParts) {
            String submitted = part.getSubmittedFileName();
            boolean file = submitted != null;
            long size = part.getSize();
            if (size >= 0) {
                totalBytes += size;
                if (totalBytes > maxBytes) {
                    return overflowSnapshot(contentType, parts, OVERFLOW_TOTAL_BYTES);
                }
            }

            if (file) {
                // D-06: never buffer full binary for matching
                parts.add(new BodySnapshot.MultipartPartView(
                        part.getName(), true, submitted, null, false));
                continue;
            }

            if (size > maxPartBytes) {
                return overflowSnapshot(contentType, parts, OVERFLOW_PART_BYTES);
            }

            TextRead textRead = readTextPartBounded(part, maxPartBytes);
            if (textRead.overflow()) {
                return overflowSnapshot(contentType, parts, OVERFLOW_PART_BYTES);
            }
            parts.add(new BodySnapshot.MultipartPartView(
                    part.getName(), false, null, textRead.value(), textRead.truncated()));
        }

        return new BodySnapshot(null, null, contentType, List.copyOf(parts), false, null);
    }

    private static BodySnapshot overflowSnapshot(
            String contentType, List<BodySnapshot.MultipartPartView> parts, String reason) {
        return new BodySnapshot(null, null, contentType, List.copyOf(parts), true, reason);
    }

    /** Used only when collecting under a known part-count overflow (skip text body budget). */
    @Nullable
    private static BodySnapshot.MultipartPartView toPartView(Part part, boolean enforceTextCap) {
        String submitted = part.getSubmittedFileName();
        if (submitted != null) {
            return new BodySnapshot.MultipartPartView(part.getName(), true, submitted, null, false);
        }
        if (!enforceTextCap) {
            return new BodySnapshot.MultipartPartView(part.getName(), false, null, null, false);
        }
        return null;
    }

    private record TextRead(String value, boolean truncated, boolean overflow) {}

    private static TextRead readTextPartBounded(Part part, int maxPartBytes) {
        try (InputStream in = part.getInputStream()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(chunk)) != -1) {
                total += read;
                if (total > maxPartBytes) {
                    return new TextRead(null, false, true);
                }
                buffer.write(chunk, 0, read);
            }
            return new TextRead(buffer.toString(StandardCharsets.UTF_8), false, false);
        } catch (IOException ex) {
            return new TextRead(null, false, true);
        }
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
