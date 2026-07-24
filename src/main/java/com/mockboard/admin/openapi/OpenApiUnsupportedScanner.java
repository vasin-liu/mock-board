package com.mockboard.admin.openapi;

import com.mockboard.admin.dto.openapi.OpenApiWarningItem;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.callbacks.Callback;
import io.swagger.v3.oas.models.servers.Server;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Collects OAS-05 / D-17 soft warnings for unsupported constructs (callbacks, webhooks,
 * non-HTTP servers). Does not remove HTTP path operations from the document.
 */
public final class OpenApiUnsupportedScanner {

    public static final String KIND_CALLBACKS = "callbacks";
    public static final String KIND_WEBHOOKS = "webhooks";
    public static final String KIND_NON_HTTP = "非 HTTP";

    public List<OpenApiWarningItem> scan(OpenAPI openAPI) {
        if (openAPI == null) {
            return List.of();
        }
        List<OpenApiWarningItem> warnings = new ArrayList<>();
        scanServers(openAPI.getServers(), warnings);
        scanPathCallbacks(openAPI, warnings);
        scanWebhooks(openAPI, warnings);
        return List.copyOf(warnings);
    }

    private static void scanServers(List<Server> servers, List<OpenApiWarningItem> warnings) {
        if (servers == null) {
            return;
        }
        for (Server server : servers) {
            if (server == null || server.getUrl() == null) {
                continue;
            }
            String url = server.getUrl().trim();
            String lower = url.toLowerCase(Locale.ROOT);
            if (lower.startsWith("ws:") || lower.startsWith("wss:")) {
                warnings.add(
                        new OpenApiWarningItem(
                                KIND_NON_HTTP,
                                url,
                                "Non-HTTP server URL is not imported as a mock endpoint"));
            }
        }
    }

    private static void scanPathCallbacks(OpenAPI openAPI, List<OpenApiWarningItem> warnings) {
        if (openAPI.getPaths() == null) {
            return;
        }
        openAPI.getPaths()
                .forEach(
                        (path, pathItem) -> {
                            if (pathItem == null) {
                                return;
                            }
                            for (Map.Entry<PathItem.HttpMethod, Operation> e :
                                    pathItem.readOperationsMap().entrySet()) {
                                Operation op = e.getValue();
                                if (op == null || op.getCallbacks() == null || op.getCallbacks().isEmpty()) {
                                    continue;
                                }
                                String location = e.getKey().name() + " " + path;
                                for (Map.Entry<String, Callback> cb : op.getCallbacks().entrySet()) {
                                    warnings.add(
                                            new OpenApiWarningItem(
                                                    KIND_CALLBACKS,
                                                    location,
                                                    "Callback '"
                                                            + cb.getKey()
                                                            + "' is not imported; HTTP operation remains available"));
                                }
                            }
                        });
    }

    private static void scanWebhooks(OpenAPI openAPI, List<OpenApiWarningItem> warnings) {
        Map<String, PathItem> webhooks = openAPI.getWebhooks();
        if (webhooks == null || webhooks.isEmpty()) {
            return;
        }
        for (String name : webhooks.keySet()) {
            warnings.add(
                    new OpenApiWarningItem(
                            KIND_WEBHOOKS,
                            name,
                            "Webhook '" + name + "' is not imported as a mock endpoint"));
        }
    }
}
