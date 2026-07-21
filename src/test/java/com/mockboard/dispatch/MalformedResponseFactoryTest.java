package com.mockboard.dispatch;

import com.mockboard.domain.MockConfig.MalformedPreset;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Locks FAULT-06 / RESEARCH Pattern 3 byte rules for malformed presets (D-09–D-12).
 * No Spring context — pure factory fixtures.
 */
class MalformedResponseFactoryTest {

    private static final String JSON_CT = "application/json";

    @Test
    void truncatedBody_halfWriteWithFullContentLength() {
        String raw = "{\"abcd\":1}";
        byte[] full = raw.getBytes(StandardCharsets.UTF_8);
        int expectedWrite = Math.max(1, full.length / 2);

        MalformedResponseFactory.MalformedPayload payload =
                MalformedResponseFactory.apply(MalformedPreset.TRUNCATED_BODY, raw);

        assertThat(payload.status()).isEqualTo(200);
        assertThat(payload.contentType()).isEqualTo(JSON_CT);
        assertThat(payload.contentLength()).isEqualTo(full.length);
        assertThat(payload.bodyBytes()).hasSize(expectedWrite);
        assertThat(payload.bodyBytes()).isEqualTo(java.util.Arrays.copyOf(full, expectedWrite));
        assertThat(payload.closeAfterWrite()).isTrue();
    }

    @Test
    void truncatedBody_emptyOrNullUsesEmptyJsonObjectThenHalfWrite() {
        byte[] source = "{}".getBytes(StandardCharsets.UTF_8);
        int expectedWrite = Math.max(1, source.length / 2);

        MalformedResponseFactory.MalformedPayload fromEmpty =
                MalformedResponseFactory.apply(MalformedPreset.TRUNCATED_BODY, "");
        MalformedResponseFactory.MalformedPayload fromNull =
                MalformedResponseFactory.apply(MalformedPreset.TRUNCATED_BODY, null);

        assertThat(fromEmpty.contentLength()).isEqualTo(source.length);
        assertThat(fromEmpty.bodyBytes()).hasSize(expectedWrite);
        assertThat(fromEmpty.bodyBytes()).isEqualTo(java.util.Arrays.copyOf(source, expectedWrite));
        assertThat(fromEmpty.closeAfterWrite()).isTrue();
        assertThat(fromEmpty.status()).isEqualTo(200);
        assertThat(fromEmpty.contentType()).isEqualTo(JSON_CT);

        assertThat(fromNull.contentLength()).isEqualTo(source.length);
        assertThat(fromNull.bodyBytes()).isEqualTo(fromEmpty.bodyBytes());
        assertThat(fromNull.closeAfterWrite()).isTrue();
    }

    @Test
    void wrongContentLength_declaresLengthPlus17() {
        String raw = "{\"ok\":true}";
        byte[] full = raw.getBytes(StandardCharsets.UTF_8);

        MalformedResponseFactory.MalformedPayload payload =
                MalformedResponseFactory.apply(MalformedPreset.WRONG_CONTENT_LENGTH, raw);

        assertThat(payload.status()).isEqualTo(200);
        assertThat(payload.contentType()).isEqualTo(JSON_CT);
        assertThat(payload.bodyBytes()).isEqualTo(full);
        assertThat(payload.contentLength()).isEqualTo(full.length + 17);
        assertThat(payload.closeAfterWrite()).isFalse();
    }

    @Test
    void invalidJson_replacesFirstCharWithBang() {
        String raw = "{\"ok\":true}";
        String corrupted = "!" + raw.substring(1);
        byte[] expected = corrupted.getBytes(StandardCharsets.UTF_8);

        MalformedResponseFactory.MalformedPayload payload =
                MalformedResponseFactory.apply(MalformedPreset.INVALID_JSON, raw);

        assertThat(payload.status()).isEqualTo(200);
        assertThat(payload.contentType()).isEqualTo(JSON_CT);
        assertThat(payload.bodyBytes()).isEqualTo(expected);
        assertThat(payload.contentLength()).isEqualTo(expected.length);
        assertThat(payload.closeAfterWrite()).isFalse();
        assertThat(new String(payload.bodyBytes(), StandardCharsets.UTF_8).charAt(0)).isEqualTo('!');
    }

    @Test
    void invalidJson_blankBecomesBang() {
        MalformedResponseFactory.MalformedPayload fromBlank =
                MalformedResponseFactory.apply(MalformedPreset.INVALID_JSON, "   ");
        MalformedResponseFactory.MalformedPayload fromEmpty =
                MalformedResponseFactory.apply(MalformedPreset.INVALID_JSON, "");
        MalformedResponseFactory.MalformedPayload fromNull =
                MalformedResponseFactory.apply(MalformedPreset.INVALID_JSON, null);

        byte[] bang = "!".getBytes(StandardCharsets.UTF_8);
        assertThat(fromBlank.bodyBytes()).isEqualTo(bang);
        assertThat(fromBlank.contentLength()).isEqualTo(1);
        assertThat(fromEmpty.bodyBytes()).isEqualTo(bang);
        assertThat(fromNull.bodyBytes()).isEqualTo(bang);
        assertThat(fromBlank.status()).isEqualTo(200);
        assertThat(fromBlank.contentType()).isEqualTo(JSON_CT);
    }
}
