package com.mockboard.admin;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot.MultipartPartView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reconstruction matrix for stored log snapshot body → BodySnapshot (D-08 / LOGN-02).
 */
class SnapshotBodyReconstructorTest {

    private SnapshotBodyReconstructor reconstructor;

    @BeforeEach
    void setUp() {
        reconstructor = new SnapshotBodyReconstructor(new ObjectMapper());
    }

    @Test
    void plainJsonBodyBuildsStringSnapshotWithContentType() {
        String bodyText = "{\"orderId\":42}";
        Map<String, String> headers = Map.of("Content-Type", "application/json");

        SnapshotBodyReconstructor.Result result = reconstructor.reconstruct(bodyText, headers);

        assertThat(result.multipartOpaque()).isFalse();
        assertThat(result.body()).isNotNull();
        BodySnapshot body = result.body();
        assertThat(body.decodedText()).isEqualTo(bodyText);
        assertThat(body.contentType()).isEqualTo("application/json");
        assertThat(body.multipartParts()).isEmpty();
        assertThat(body.multipartOverflow()).isFalse();
    }

    @Test
    void multipartTextPartMapsToMultipartPartView() {
        String summary =
                """
                {"kind":"multipart","overflow":false,"parts":[\
                {"name":"token","file":false,"text":"abc-123"}\
                ]}
                """
                        .strip();

        SnapshotBodyReconstructor.Result result =
                reconstructor.reconstruct(
                        summary, Map.of("content-type", "multipart/form-data; boundary=----x"));

        assertThat(result.multipartOpaque()).isFalse();
        assertThat(result.body()).isNotNull();
        BodySnapshot body = result.body();
        assertThat(body.decodedText()).isNull();
        assertThat(body.multipartParts()).hasSize(1);
        MultipartPartView part = body.multipartParts().getFirst();
        assertThat(part.name()).isEqualTo("token");
        assertThat(part.file()).isFalse();
        assertThat(part.textValue()).isEqualTo("abc-123");
        assertThat(part.submittedFilename()).isNull();
        // Never treat summary JSON as string CONTAINS source
        assertThat(body.decodedText()).isNotEqualTo(summary);
    }

    @Test
    void multipartFilePartSetsSubmittedFilenameAndNullTextValueOpaque() {
        String summary =
                """
                {"kind":"multipart","overflow":false,"parts":[\
                {"name":"upload","file":true,"filename":"big.bin"}\
                ]}
                """
                        .strip();

        SnapshotBodyReconstructor.Result result = reconstructor.reconstruct(summary, Map.of());

        assertThat(result.multipartOpaque()).isTrue();
        assertThat(result.body()).isNotNull();
        MultipartPartView part = result.body().multipartParts().getFirst();
        assertThat(part.file()).isTrue();
        assertThat(part.submittedFilename()).isEqualTo("big.bin");
        assertThat(part.textValue()).isNull();
        assertThat(result.body().decodedText()).isNull();
    }

    @Test
    void multipartOverflowSetsOverflowAndOpaque() {
        String summary =
                """
                {"kind":"multipart","overflow":true,"overflowReason":"PART_COUNT","parts":[\
                {"name":"kept","file":false,"text":"v"}\
                ]}
                """
                        .strip();

        SnapshotBodyReconstructor.Result result = reconstructor.reconstruct(summary, null);

        assertThat(result.multipartOpaque()).isTrue();
        assertThat(result.body()).isNotNull();
        assertThat(result.body().multipartOverflow()).isTrue();
        assertThat(result.body().multipartOverflowReason()).isEqualTo("PART_COUNT");
        assertThat(result.body().decodedText()).isNull();
    }

    @Test
    void blankBodyReturnsNullBodyNotOpaque() {
        assertThat(reconstructor.reconstruct(null, Map.of()).body()).isNull();
        assertThat(reconstructor.reconstruct(null, Map.of()).multipartOpaque()).isFalse();
        assertThat(reconstructor.reconstruct("   ", Map.of()).body()).isNull();
        assertThat(reconstructor.reconstruct("", null).multipartOpaque()).isFalse();
    }

    @Test
    void corruptMultipartLookingJsonIsOpaqueAndNeverStringContainsSource() {
        // Truncated mid-summary — starts with { and contains "kind" but is not valid JSON
        String corrupt = "{\"kind\":\"multipart\",\"overflow\":false,\"parts\":[{\"name\":\"tok";

        SnapshotBodyReconstructor.Result result = reconstructor.reconstruct(corrupt, Map.of());

        assertThat(result.multipartOpaque()).isTrue();
        // Either null body or parts path — never decodedText equal to the raw summary blob
        if (result.body() == null) {
            assertThat(result.body()).isNull();
        } else {
            assertThat(result.body().decodedText()).isNotEqualTo(corrupt);
        }
        // Prefer null body for unparseable multipart intent (A5)
        assertThat(result.body()).isNull();
    }

    @Test
    void valueTruncatedPartSetsOpaque() {
        String summary =
                """
                {"kind":"multipart","overflow":false,"parts":[\
                {"name":"bio","file":false,"text":"partial","valueTruncated":true}\
                ]}
                """
                        .strip();

        SnapshotBodyReconstructor.Result result = reconstructor.reconstruct(summary, Map.of());

        assertThat(result.multipartOpaque()).isTrue();
        assertThat(result.body().multipartParts().getFirst().valueTruncated()).isTrue();
        assertThat(result.body().multipartParts().getFirst().textValue()).isEqualTo("partial");
    }

    @Test
    void filePartNeverCopiesPlantedTextIntoTextValue() {
        // Even if a hostile/corrupt summary embeds "text" on a file part, reconstruct must drop it
        String summary =
                """
                {"kind":"multipart","overflow":false,"parts":[\
                {"name":"upload","file":true,"filename":"x.bin","text":"PLANTED-BINARY"}\
                ]}
                """
                        .strip();

        SnapshotBodyReconstructor.Result result = reconstructor.reconstruct(summary, Map.of());

        assertThat(result.body().multipartParts().getFirst().textValue()).isNull();
        assertThat(result.multipartOpaque()).isTrue();
    }
}
