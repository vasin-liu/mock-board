package com.mockboard.engine.script;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.PolyglotException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScriptFakerBridgeTest {

    private GraalJsContextFactory contextFactory;
    private ScriptBindings bindings;

    @BeforeEach
    void setUp() {
        contextFactory = new GraalJsContextFactory();
        bindings = new ScriptBindings();
    }

    @Test
    void faker_rejectsNonWhitelistedProvider() {
        try (Context context = contextFactory.create()) {
            injectBindings(context);

            assertThatThrownBy(() -> context.eval("js", "faker('evil.hack')"))
                    .isInstanceOf(PolyglotException.class)
                    .hasMessageContaining("not allowed");
        }
    }

    @Test
    void faker_acceptsWhitelistedProvider() {
        try (Context context = contextFactory.create()) {
            injectBindings(context);

            String name = context.eval("js", "String(faker('name.fullName'))").asString();
            assertThat(name).isNotBlank();
        }
    }

    @Test
    void uuid_andNow_areNonEmpty() {
        try (Context context = contextFactory.create()) {
            injectBindings(context);

            assertThat(context.eval("js", "uuid()").asString()).isNotBlank();
            assertThat(context.eval("js", "now()").asString()).isNotBlank();
        }
    }

    private void injectBindings(Context context) {
        context.getBindings("js").putMember("__host", bindings);
        context.eval(
                "js",
                """
                globalThis.uuid = () => __host.uuid();
                globalThis.now = () => __host.now();
                globalThis.faker = (path) => __host.faker(path);
                """);
    }
}
