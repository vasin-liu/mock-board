package com.mockboard.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Forwards client-side routes to the SPA shell when the admin UI is served from Spring static
 * resources (production jar). API and actuator paths are excluded.
 */
@Configuration
public class SpaFallbackConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/logs").setViewName("forward:/index.html");
        registry.addViewController("/settings").setViewName("forward:/index.html");
        registry.addViewController("/migration").setViewName("forward:/index.html");
        registry.addViewController("/openapi").setViewName("forward:/index.html");
    }
}
