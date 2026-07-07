package com.mockboard.engine.script;

import org.graalvm.polyglot.HostAccess;

/**
 * Central {@link HostAccess} policy for GraalJS script execution (D-25, D-36).
 *
 * <p>Only members annotated with {@link HostAccess.Export} are visible to guest scripts.
 * Planned host bridges ({@code faker}, {@code uuid()}, {@code now()}) will use {@code @Export}
 * in plan 09-02 (D-23, D-24).
 */
public final class ScriptHostAccess {

    /** Deny-by-default host access: {@code @HostAccess.Export} members only. */
    public static final HostAccess POLICY =
            HostAccess.newBuilder().allowAccessAnnotatedBy(HostAccess.Export.class).build();

    private ScriptHostAccess() {}
}
