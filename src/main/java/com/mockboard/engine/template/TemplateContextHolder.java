package com.mockboard.engine.template;

/**
 * Render-scoped {@link TemplateContext} while Handlebars applies against an empty root map (D-09).
 */
public final class TemplateContextHolder {

    private static final ThreadLocal<TemplateContext> CURRENT = new ThreadLocal<>();

    private TemplateContextHolder() {}

    public static void set(TemplateContext context) {
        CURRENT.set(context);
    }

    public static TemplateContext require() {
        TemplateContext context = CURRENT.get();
        if (context == null) {
            throw new IllegalStateException("No TemplateContext bound for current render");
        }
        return context;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
