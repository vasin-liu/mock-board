package com.mockboard.engine.script;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.PolyglotException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GraalJsContextFactoryTest {

    private GraalJsContextFactory factory;
    private PrintStream originalOut;

    @BeforeEach
    void setUp() {
        factory = new GraalJsContextFactory();
        originalOut = System.out;
    }

    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
    }

    @Test
    void create_rejectsJavaTypeHostClassLookup() {
        try (Context context = factory.create()) {
            assertThatThrownBy(() -> context.eval("js", "Java.type('java.lang.Runtime')"))
                    .isInstanceOf(PolyglotException.class);
        }
    }

    @Test
    void create_suppressesConsoleOutput() {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured));

        try (Context context = factory.create()) {
            context.eval("js", "console.log('sandbox-side-channel');");
        }

        assertThat(captured.toString()).isEmpty();
    }

    @Test
    void closeAndForceClose_doNotLeak() {
        Context context = factory.create();
        assertThatCode(context::close).doesNotThrowAnyException();

        Context forced = factory.create();
        assertThatCode(() -> factory.forceClose(forced)).doesNotThrowAnyException();
    }
}
