package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 24 D-06 / TRY-01: additive Sample.parts Jackson serde (wire key {@code parts}).
 */
class TryMatchRequestSamplePartsSerdeTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void partsArrayRoundTripsNameFileSubmittedFilenameAndTextValue() throws Exception {
        var sample =
                new TryMatchRequest.Sample(
                        "POST",
                        "/upload",
                        null,
                        null,
                        null,
                        List.of(
                                new TryMatchRequest.SamplePart("token", false, null, "abc"),
                                new TryMatchRequest.SamplePart("file", true, "a.pdf", null)));

        String json = MAPPER.writeValueAsString(sample);
        assertThat(json).contains("\"parts\"");
        assertThat(json).doesNotContain("multipartParts");

        TryMatchRequest.Sample restored = MAPPER.readValue(json, TryMatchRequest.Sample.class);

        assertThat(restored.method()).isEqualTo("POST");
        assertThat(restored.path()).isEqualTo("/upload");
        assertThat(restored.parts()).hasSize(2);
        assertThat(restored.parts().get(0).name()).isEqualTo("token");
        assertThat(restored.parts().get(0).file()).isFalse();
        assertThat(restored.parts().get(0).submittedFilename()).isNull();
        assertThat(restored.parts().get(0).textValue()).isEqualTo("abc");
        assertThat(restored.parts().get(1).name()).isEqualTo("file");
        assertThat(restored.parts().get(1).file()).isTrue();
        assertThat(restored.parts().get(1).submittedFilename()).isEqualTo("a.pdf");
        assertThat(restored.parts().get(1).textValue()).isNull();
    }

    @Test
    void historicalSampleJsonWithoutPartsDeserializesWithPartsNull() throws Exception {
        String legacy =
                """
                {
                  "method": "GET",
                  "path": "/api/pay",
                  "query": {"tier": ["vip"]},
                  "headers": {"content-type": "application/json"},
                  "body": "{}"
                }
                """;

        TryMatchRequest.Sample restored = MAPPER.readValue(legacy, TryMatchRequest.Sample.class);

        assertThat(restored.method()).isEqualTo("GET");
        assertThat(restored.path()).isEqualTo("/api/pay");
        assertThat(restored.body()).isEqualTo("{}");
        assertThat(restored.parts()).isNull();
    }

    @Test
    void wireShapeFromPartsExample() throws Exception {
        String withParts =
                """
                {
                  "method": "POST",
                  "path": "/upload",
                  "headers": {"content-type": "multipart/form-data"},
                  "parts": [
                    {"name": "token", "file": false, "textValue": "abc"},
                    {"name": "file", "file": true, "submittedFilename": "a.pdf"}
                  ]
                }
                """;

        TryMatchRequest.Sample restored = MAPPER.readValue(withParts, TryMatchRequest.Sample.class);

        assertThat(restored.parts()).hasSize(2);
        assertThat(restored.parts().get(0).name()).isEqualTo("token");
        assertThat(restored.parts().get(0).file()).isFalse();
        assertThat(restored.parts().get(0).textValue()).isEqualTo("abc");
        assertThat(restored.parts().get(1).submittedFilename()).isEqualTo("a.pdf");
        assertThat(restored.body()).isNull();
    }
}
