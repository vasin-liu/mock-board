package com.mockboard.engine.template;

import com.github.jknack.handlebars.Handlebars;
import com.mockboard.engine.template.helper.FakerHelper;
import com.mockboard.engine.template.helper.RequestHelpers;
import com.mockboard.engine.template.helper.TimeHelpers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Single configured Handlebars instance with Mockboard helper set only (D-09/D-45).
 */
@Configuration
public class MockboardHandlebars {

    @Bean
    Handlebars handlebars() {
        Handlebars handlebars = new Handlebars();
        handlebars.registerHelper("method", RequestHelpers.method());
        handlebars.registerHelper("path", RequestHelpers.path());
        handlebars.registerHelper("queryParam", RequestHelpers.queryParam());
        handlebars.registerHelper("header", RequestHelpers.header());
        handlebars.registerHelper("body", RequestHelpers.body());
        handlebars.registerHelper("urlParam", RequestHelpers.urlParam());
        handlebars.registerHelper("faker", FakerHelper.faker());
        handlebars.registerHelper("now", TimeHelpers.now());
        handlebars.registerHelper("date", TimeHelpers.date());
        handlebars.registerHelper("uuid", TimeHelpers.uuid());
        return handlebars;
    }
}
