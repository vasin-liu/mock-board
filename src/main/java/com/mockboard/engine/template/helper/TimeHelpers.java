package com.mockboard.engine.template.helper;

import com.github.jknack.handlebars.Helper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/** UTC time and UUID helpers for template branches (D-25). */
public final class TimeHelpers {

    private TimeHelpers() {}

    public static Helper<Object> now() {
        return (context, options) -> Instant.now().toString();
    }

    public static Helper<Object> date() {
        return (context, options) -> LocalDate.now(ZoneOffset.UTC).toString();
    }

    public static Helper<Object> uuid() {
        return (context, options) -> UUID.randomUUID().toString();
    }
}
