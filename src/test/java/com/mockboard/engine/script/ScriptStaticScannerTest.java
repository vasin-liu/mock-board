package com.mockboard.engine.script;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScriptStaticScannerTest {

    private final ScriptStaticScanner scanner = new ScriptStaticScanner();

    @ParameterizedTest(name = "rejects {0}")
    @MethodSource("forbiddenPatterns")
    void scan_rejectsForbiddenPattern(String label, String source) {
        assertThatThrownBy(() -> scanner.scan(source))
                .isInstanceOf(ScriptCompileException.class)
                .hasMessageContaining(label);
    }

    static Stream<Arguments> forbiddenPatterns() {
        return Stream.of(
                Arguments.of("Java.type", "var r = Java.type('java.lang.Runtime');"),
                Arguments.of("Packages.", "Packages.java.lang.System.exit(0);"),
                Arguments.of("Polyglot.import", "Polyglot.import('java');"),
                Arguments.of("load(", "load('file.js');"),
                Arguments.of("importPackage", "importPackage(java.lang);"),
                Arguments.of("importClass", "importClass(java.lang.Runtime);"),
                Arguments.of("java.lang", "var x = java.lang.Runtime;"),
                Arguments.of("javax.", "javax.script.ScriptEngineManager;"),
                Arguments.of("com.sun.", "com.sun.management.internal.VMManagement;"),
                Arguments.of("Runtime", "Runtime.getRuntime();"),
                Arguments.of("ProcessBuilder", "new ProcessBuilder('id');"));
    }

    @Test
    void scan_acceptsBenignScript() {
        String source = "return { status: 200, body: {} };";
        assertThatCode(() -> scanner.scan(source)).doesNotThrowAnyException();
    }

    @Test
    void scan_acceptsBlankSource() {
        assertThatCode(() -> scanner.scan("   ")).doesNotThrowAnyException();
    }
}
