package com.mockboard.dispatch;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockPart;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class RequestBodyReaderTest {

    @Test
    void readsNormalJsonBody() throws IOException {
        var reader = new RequestBodyReader(1024);
        var request = new MockHttpServletRequest();
        request.setContentType("application/json");
        request.setContent("{\"a\":1}".getBytes(StandardCharsets.UTF_8));

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.decodedText()).isEqualTo("{\"a\":1}");
        assertThat(snapshot.multipartOverflow()).isFalse();
    }

    @Test
    void readsGzipBody() throws IOException {
        byte[] gzip = gzip("hello");
        var reader = new RequestBodyReader(1024);
        var request = new MockHttpServletRequest();
        request.setContentType("text/plain");
        request.addHeader("Content-Encoding", "gzip");
        request.setContent(gzip);

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.decodedText()).isEqualTo("hello");
    }

    @Test
    void resolvesCharsetFromContentType() throws IOException {
        byte[] bytes = "こんにちは".getBytes(Charset.forName("Shift_JIS"));
        var reader = new RequestBodyReader(1024);
        var request = new MockHttpServletRequest();
        request.setContentType("text/plain; charset=Shift_JIS");
        request.setContent(bytes);

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.decodedText()).isEqualTo("こんにちは");
    }

    @Test
    void returnsNullWhenBodyExceedsMax() throws IOException {
        var reader = new RequestBodyReader(4);
        var request = new MockHttpServletRequest();
        request.setContentType("text/plain");
        request.setContent("toolong".getBytes(StandardCharsets.UTF_8));

        assertThat(reader.read(request)).isNull();
    }

    @Test
    void multipartReturnsPartsAwareSnapshot() throws Exception {
        // D-01: multipart/* must never return null; D-06: file = metadata only
        var reader = new RequestBodyReader(1024, 32, 65536);
        var request = new MockHttpServletRequest();
        request.setContentType("multipart/form-data; boundary=abc");
        request.addPart(new MockPart("token", "abc".getBytes(StandardCharsets.UTF_8)));
        request.addPart(new MockPart("file", "report.pdf", "binary-bytes".getBytes(StandardCharsets.UTF_8)));

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.contentType()).startsWith("multipart/");
        assertThat(snapshot.decodedText()).isNull();
        assertThat(snapshot.multipartOverflow()).isFalse();
        assertThat(snapshot.multipartParts()).hasSize(2);

        var token = snapshot.multipartParts().stream()
                .filter(p -> "token".equals(p.name()))
                .findFirst()
                .orElseThrow();
        assertThat(token.file()).isFalse();
        assertThat(token.textValue()).isEqualTo("abc");
        assertThat(token.submittedFilename()).isNull();

        var file = snapshot.multipartParts().stream()
                .filter(p -> "file".equals(p.name()))
                .findFirst()
                .orElseThrow();
        assertThat(file.file()).isTrue();
        assertThat(file.submittedFilename()).isEqualTo("report.pdf");
        assertThat(file.textValue()).isNullOrEmpty();
    }

    @Test
    void multipartOverflowWhenTooManyParts() throws Exception {
        // D-04/D-05: over maxParts → non-null soft-miss overflow snapshot
        var reader = new RequestBodyReader(1024, 2, 65536);
        var request = new MockHttpServletRequest();
        request.setContentType("multipart/form-data; boundary=abc");
        request.addPart(new MockPart("a", "1".getBytes(StandardCharsets.UTF_8)));
        request.addPart(new MockPart("b", "2".getBytes(StandardCharsets.UTF_8)));
        request.addPart(new MockPart("c", "3".getBytes(StandardCharsets.UTF_8)));

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.multipartOverflow()).isTrue();
        assertThat(snapshot.multipartOverflowReason()).isNotBlank();
        assertThat(snapshot.multipartOverflowReason()).containsIgnoringCase("part");
    }

    @Test
    void multipartOverflowWhenTextPartExceedsMaxPartBytes() throws Exception {
        // D-04/D-05: oversize text part vs maxPartBytes → overflow, no 500
        var reader = new RequestBodyReader(1024, 32, 4);
        var request = new MockHttpServletRequest();
        request.setContentType("multipart/form-data; boundary=abc");
        request.addPart(new MockPart("token", "toolong".getBytes(StandardCharsets.UTF_8)));

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.multipartOverflow()).isTrue();
        assertThat(snapshot.multipartOverflowReason()).isNotBlank();
    }

    @Test
    void emptyBodyReturnsEmptySnapshot() throws IOException {
        var reader = new RequestBodyReader(1024);
        var request = new MockHttpServletRequest();
        request.setContentType("application/json");
        request.setContent(new byte[0]);

        var snapshot = reader.read(request);

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.decodedText()).isEmpty();
    }

    private static byte[] gzip(String text) throws IOException {
        var out = new java.io.ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(out)) {
            gzip.write(text.getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }
}
