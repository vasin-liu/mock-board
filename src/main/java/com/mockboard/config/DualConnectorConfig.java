package com.mockboard.config;

import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reserves the dispatch-plane port (D-04). Adds a SECOND embedded-Tomcat HTTP connector bound to
 * {@code mock.port}, giving Phase 2's catch-all dispatcher a clean mount point physically isolated
 * from the management plane ({@code server.port}) — so admin routes can never be swallowed by mock
 * traffic (T-1-07).
 *
 * <p>Phase 1 ONLY reserves the connector. No servlet/filter/RouterFunction/catch-all is registered
 * here — that is Phase 2. Additional connectors (Boot 3's {@code addAdditionalTomcatConnectors},
 * renamed to {@code addAdditionalConnectors} in Boot 4) bypass Boot's standard connector
 * customizers (Pitfall 5), so the port is set explicitly at construction; the connector binds all
 * interfaces (0.0.0.0) by default, matching DATA-03 team reachability.
 */
@Configuration(proxyBeanMethods = false)
public class DualConnectorConfig {

    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> mockPortConnectorCustomizer(
            @Value("${mock.port:8081}") int mockPort) {
        return factory -> {
            Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
            connector.setPort(mockPort);
            factory.addAdditionalConnectors(connector);
            // D-02 / RESEARCH Pattern 3: Filter-time getParts() on mock.port needs casual
            // multipart parsing because MockDispatchFilter terminates before DispatcherServlet
            // multipart-config applies. Shared Context also covers admin (RESEARCH A5).
            factory.addContextCustomizers(context -> context.setAllowCasualMultipartParsing(true));
        };
    }
}
