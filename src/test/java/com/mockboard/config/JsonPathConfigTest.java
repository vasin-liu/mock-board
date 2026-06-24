package com.mockboard.config;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.spi.json.Jackson3JsonProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class JsonPathConfigTest {

    @Autowired
    JsonPathConfig jsonPathConfig;

    @Test
    void configuresJackson3JsonProviderAsDefault() {
        jsonPathConfig.configureJsonPath();
        assertThat(Configuration.defaultConfiguration().jsonProvider())
                .isInstanceOf(Jackson3JsonProvider.class);
    }
}
