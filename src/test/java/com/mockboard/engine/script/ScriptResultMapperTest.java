package com.mockboard.engine.script;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;

class ScriptResultMapperTest {

    private ObjectMapper objectMapper;
    private GraalJsContextFactory contextFactory;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        contextFactory = new GraalJsContextFactory();
    }

    @Test
    void fullObjectReturn_extractsStatusHeadersAndBody() {
        ScriptResult result =
                map(
                        """
                        return {
                          status: 201,
                          headers: { 'X-Custom': '1', 'Content-Type': 'text/plain' },
                          body: 'created'
                        };
                        """);

        assertThat(result.status()).isEqualTo(OptionalInt.of(201));
        assertThat(result.headers()).containsEntry("X-Custom", "1");
        assertThat(result.headers()).containsEntry("Content-Type", "text/plain");
        assertThat(new String(result.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("created");
        assertThat(result.contentType()).isEqualTo("text/plain");
    }

    @Test
    void primitiveReturn_isBodyOnly() {
        ScriptResult result = map("return 'hello';");

        assertThat(result.status()).isEmpty();
        assertThat(result.headers()).isEmpty();
        assertThat(new String(result.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("hello");
        assertThat(result.contentType()).isNull();
    }

    @Test
    void nullBody_isEmptyBytes() {
        ScriptResult result = map("return { status: 200, body: null };");

        assertThat(result.bodyBytes()).isEmpty();
    }

    @Test
    void undefinedBody_isEmptyBytes() {
        ScriptResult result = map("return { status: 200 };");

        assertThat(result.bodyBytes()).isEmpty();
    }

    @Test
    void objectBodyWithoutContentType_defaultsToApplicationJson() {
        ScriptResult result = map("return { body: { ok: true, id: 7 } };");

        assertThat(result.contentType()).isEqualTo("application/json");
        assertThat(new String(result.bodyBytes(), StandardCharsets.UTF_8)).contains("\"ok\":true");
    }

    @Test
    void objectBodyString_serializedAsUtf8() {
        ScriptResult result = map("return { body: { message: '你好' } };");

        assertThat(new String(result.bodyBytes(), StandardCharsets.UTF_8)).contains("你好");
    }

    @Test
    void headersReturnedSeparatelyForCallerMerge() {
        ScriptResult result = map("return { headers: { 'X-Trace': 'abc' }, body: 'ok' };");

        assertThat(result.headers()).isEqualTo(Map.of("X-Trace", "abc"));
        assertThat(result.status()).isEmpty();
    }

    private ScriptResult map(String script) {
        try (Context context = contextFactory.create()) {
            Value value = context.eval("js", wrap(script));
            return ScriptResultMapper.map(
                    value, new ScriptResultMapper.BranchDefaults("application/xml", 200), objectMapper);
        }
    }

    private static String wrap(String userScript) {
        return "(function () { \"use strict\";\n" + userScript + "\n})();";
    }
}
