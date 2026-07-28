package com.mockboard.admin;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers {@link ImexPayloadSizeInterceptor} on IMEX and OpenAPI admin paths (D-03).
 */
@Configuration
public class ImexPayloadSizeInterceptorConfig implements WebMvcConfigurer {

    private final ImexPayloadSizeInterceptor interceptor;

    public ImexPayloadSizeInterceptorConfig(ImexPayloadSizeInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor)
                .addPathPatterns("/api/import-export/**", "/api/openapi/**");
    }
}
