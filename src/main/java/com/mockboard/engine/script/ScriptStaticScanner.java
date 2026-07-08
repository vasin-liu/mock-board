package com.mockboard.engine.script;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Save-time static scan for forbidden host-escape patterns in user scripts (D-19).
 *
 * <p>Assumes the caller already enforced the 1MB source limit (D-21).
 */
@Component
public class ScriptStaticScanner {

    private record ForbiddenRule(String label, Pattern pattern) {}

    private static final List<ForbiddenRule> RULES =
            List.of(
                    rule("Java.type", "Java\\.type"),
                    rule("Packages.", "Packages\\."),
                    rule("Polyglot.import", "Polyglot\\.import"),
                    rule("load(", "\\bload\\s*\\("),
                    rule("importPackage", "importPackage"),
                    rule("importClass", "importClass"),
                    rule("java.lang", "java\\.lang"),
                    rule("javax.", "javax\\."),
                    rule("com.sun.", "com\\.sun\\."),
                    rule("Runtime", "\\bRuntime\\b"),
                    rule("ProcessBuilder", "\\bProcessBuilder\\b"));

    public void scan(String source) {
        if (source == null || source.isBlank()) {
            return;
        }
        for (ForbiddenRule rule : RULES) {
            if (rule.pattern().matcher(source).find()) {
                throw new ScriptCompileException(
                        "Forbidden construct detected: " + rule.label());
            }
        }
    }

    private static ForbiddenRule rule(String label, String regex) {
        return new ForbiddenRule(label, Pattern.compile(regex, Pattern.CASE_INSENSITIVE));
    }
}
