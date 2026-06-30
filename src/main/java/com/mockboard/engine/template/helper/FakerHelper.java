package com.mockboard.engine.template.helper;

import com.github.jknack.handlebars.Helper;
import com.github.jknack.handlebars.Options;
import com.mockboard.engine.template.TemplateRenderException;
import net.datafaker.Faker;

import java.util.Locale;
import java.util.Set;

/**
 * Mockoon-style {{faker 'provider.method'}} helper backed by Datafaker zh_CN (D-22/D-23/D-24).
 */
public final class FakerHelper {

    private static final Faker FAKER = new Faker(new Locale("zh", "CN"));

    public static final Set<String> WHITELISTED_PROVIDERS =
            Set.of("name", "internet", "phone", "address", "date", "number", "lorem", "uuid");

    private FakerHelper() {}

    public static Helper<Object> faker() {
        return (context, options) -> resolve(resolvePath(context, options));
    }

    public static Object resolve(String path) {
        if (path == null || path.isBlank()) {
            throw new TemplateRenderException("Faker path is required");
        }
        String[] parts = path.trim().split("\\.");
        if (parts.length < 2) {
            throw new TemplateRenderException("Invalid faker path: " + path);
        }
        String provider = parts[0];
        if (!WHITELISTED_PROVIDERS.contains(provider)) {
            throw new TemplateRenderException("Faker provider not allowed: " + provider);
        }
        String method = parts[1];
        return switch (provider) {
            case "name" -> resolveName(method);
            case "internet" -> resolveInternet(method);
            case "phone" -> resolvePhone(method);
            case "address" -> resolveAddress(method);
            case "date" -> resolveDate(method);
            case "number" -> resolveNumber(method);
            case "lorem" -> resolveLorem(method);
            case "uuid" -> resolveUuid(method);
            default -> throw new TemplateRenderException("Faker provider not allowed: " + provider);
        };
    }

    private static Object resolveName(String method) {
        return switch (method) {
            case "fullName" -> FAKER.name().fullName();
            case "firstName" -> FAKER.name().firstName();
            case "lastName" -> FAKER.name().lastName();
            default -> throw unknownMethod("name", method);
        };
    }

    private static Object resolveInternet(String method) {
        return switch (method) {
            case "emailAddress", "email" -> FAKER.internet().emailAddress();
            case "url" -> FAKER.internet().url();
            case "uuid" -> FAKER.internet().uuid();
            default -> throw unknownMethod("internet", method);
        };
    }

    private static Object resolvePhone(String method) {
        return switch (method) {
            case "cellPhone", "phoneNumber" -> FAKER.phoneNumber().cellPhone();
            default -> throw unknownMethod("phone", method);
        };
    }

    private static Object resolveAddress(String method) {
        return switch (method) {
            case "city" -> FAKER.address().city();
            case "fullAddress", "streetAddress" -> FAKER.address().fullAddress();
            default -> throw unknownMethod("address", method);
        };
    }

    private static Object resolveDate(String method) {
        return switch (method) {
            case "birthday" -> FAKER.date().birthday().toString();
            default -> throw unknownMethod("date", method);
        };
    }

    private static Object resolveNumber(String method) {
        return switch (method) {
            case "digits" -> FAKER.number().digits(6);
            case "numberBetween" -> String.valueOf(FAKER.number().numberBetween(1, 1000));
            default -> throw unknownMethod("number", method);
        };
    }

    private static Object resolveLorem(String method) {
        return switch (method) {
            case "word" -> FAKER.lorem().word();
            case "sentence" -> FAKER.lorem().sentence();
            default -> throw unknownMethod("lorem", method);
        };
    }

    private static Object resolveUuid(String method) {
        return switch (method) {
            case "v4", "uuid" -> FAKER.internet().uuid();
            default -> throw unknownMethod("uuid", method);
        };
    }

    private static TemplateRenderException unknownMethod(String provider, String method) {
        return new TemplateRenderException("Unknown faker method: " + provider + "." + method);
    }

    private static String resolvePath(Object context, Options options) {
        String fromParam = paramAt(options, 0);
        if (!fromParam.isEmpty()) {
            return fromParam;
        }
        return literalContext(context);
    }

    private static String literalContext(Object context) {
        if (context == null) {
            return "";
        }
        String text = context.toString().trim();
        if ((text.startsWith("'") && text.endsWith("'")) || (text.startsWith("\"") && text.endsWith("\""))) {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }

    private static String paramAt(Options options, int index) {
        if (options.params == null || options.params.length <= index) {
            return "";
        }
        Object raw = options.params[index];
        return raw != null ? raw.toString() : "";
    }
}
