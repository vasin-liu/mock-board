package com.mockboard.engine.script;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.EnvironmentAccess;
import org.graalvm.polyglot.io.IOAccess;
import org.graalvm.polyglot.PolyglotAccess;
import org.springframework.stereotype.Component;

import java.io.OutputStream;

/**
 * Builds deny-by-default GraalJS {@link Context} instances for per-request script execution (D-25, D-36).
 */
@Component
public class GraalJsContextFactory {

    private final Engine sharedEngine;

    public GraalJsContextFactory() {
        this.sharedEngine = Engine.newBuilder().build();
    }

    /** Creates a fresh sandboxed context; caller must {@link Context#close()} after use. */
    public Context create() {
        return Context.newBuilder("js")
                .engine(sharedEngine)
                .allowHostAccess(ScriptHostAccess.POLICY)
                .allowHostClassLookup(className -> false)
                .allowIO(IOAccess.NONE)
                .allowCreateThread(false)
                .allowNativeAccess(false)
                .allowCreateProcess(false)
                .allowEnvironmentAccess(EnvironmentAccess.NONE)
                .allowPolyglotAccess(PolyglotAccess.NONE)
                .option("js.ecmascript-version", "2022")
                .out(OutputStream.nullOutputStream())
                .err(OutputStream.nullOutputStream())
                .build();
    }

    /** Force-closes a context from a timeout watchdog thread (D-16). */
    public void forceClose(Context context) {
        if (context != null) {
            context.close(true);
        }
    }
}
