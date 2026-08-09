package com.mockboard.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.catalina.core.StandardContext;
import org.junit.jupiter.api.Test;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;

class DualConnectorConfigMultipartTest {

    @Test
    void enablesAllowCasualMultipartParsingOnContext() {
        DualConnectorConfig config = new DualConnectorConfig();
        WebServerFactoryCustomizer<TomcatServletWebServerFactory> customizer =
                config.mockPortConnectorCustomizer(18081);

        TomcatServletWebServerFactory factory = new TomcatServletWebServerFactory();
        customizer.customize(factory);

        StandardContext context = new StandardContext();
        assertThat(context.getAllowCasualMultipartParsing()).isFalse();

        factory.getContextCustomizers().forEach(cc -> cc.customize(context));

        assertThat(context.getAllowCasualMultipartParsing()).isTrue();
    }
}
