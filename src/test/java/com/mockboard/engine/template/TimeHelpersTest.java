package com.mockboard.engine.template;

import com.github.jknack.handlebars.Handlebars;
import com.mockboard.engine.template.helper.TimeHelpers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class TimeHelpersTest {

    private static final Pattern UUID_V4 =
            Pattern.compile(
                    "^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$",
                    Pattern.CASE_INSENSITIVE);

    private Handlebars handlebars;

    @BeforeEach
    void setUp() {
        handlebars = new Handlebars();
        handlebars.registerHelper("now", TimeHelpers.now());
        handlebars.registerHelper("date", TimeHelpers.date());
        handlebars.registerHelper("uuid", TimeHelpers.uuid());
    }

    @Test
    void now_isIsoInstant() throws Exception {
        String value = handlebars.compileInline("{{now}}").apply(null);
        assertThat(value).contains("T");
    }

    @Test
    void date_isUtcYyyyMmDd() throws Exception {
        String value = handlebars.compileInline("{{date}}").apply(null);
        assertThat(value).hasSize(10);
        assertThat(value).matches("\\d{4}-\\d{2}-\\d{2}");
    }

    @Test
    void uuid_isValidV4() throws Exception {
        String value = handlebars.compileInline("{{uuid}}").apply(null);
        assertThat(value).matches(UUID_V4);
    }
}
