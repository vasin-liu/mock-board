package com.mockboard.engine.script;

import com.mockboard.engine.template.helper.FakerHelper;
import org.graalvm.polyglot.HostAccess;

import java.time.Instant;
import java.util.UUID;

/**
 * Minimal {@link HostAccess.Export} host bridges for guest scripts (D-23, D-24).
 *
 * <p>Only {@code faker}, {@code uuid()}, and {@code now()} are exposed — no {@link HostAccess#ALL}.
 */
public class ScriptBindings {

    @HostAccess.Export
    public Object faker(String path) {
        return FakerHelper.resolve(path);
    }

    @HostAccess.Export
    public String uuid() {
        return UUID.randomUUID().toString();
    }

    @HostAccess.Export
    public String now() {
        return Instant.now().toString();
    }
}
