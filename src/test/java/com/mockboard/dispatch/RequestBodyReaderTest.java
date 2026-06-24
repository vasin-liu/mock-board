package com.mockboard.dispatch;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.io.ByteArrayInputStream;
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
    void returnsNullForMultipart() throws IOException {
        var reader = new RequestBodyReader(1024);
        var request = new MockHttpServletRequest();
        request.setContentType("multipart/form-data; boundary=abc");
        request.setContent("ignored".getBytes(StandardCharsets.UTF_8));

        assertThat(reader.read(request)).isNull();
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
