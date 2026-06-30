package com.mockboard.dispatch;

import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.template.TemplateRenderService;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import tools.jackson.databind.ObjectMapper;

import java.util.EnumSet;

@Configuration(proxyBeanMethods = false)
public class MockDispatchFilterConfig {

    @Bean
    public DelayScheduler delayScheduler(
            @Value("${mock.delay.pool-size:64}") int poolSize,
            @Value("${mock.delay.queue-capacity:256}") int queueCapacity) {
        return new DelayScheduler(poolSize, queueCapacity);
    }

    @Bean
    public RequestBodyReader requestBodyReader(
            @Value("${mock.matching.request-body-max-bytes:1048576}") int maxBytes) {
        return new RequestBodyReader(maxBytes);
    }

    @Bean
    public FilterRegistrationBean<MockDispatchFilter> mockDispatchFilter(
            @Value("${mock.port:8081}") int mockPort,
            RouteRegistry registry,
            RequestBodyReader bodyReader,
            TemplateRenderService templateRenderService,
            DelayScheduler delayScheduler,
            ObjectMapper objectMapper) {
        FilterRegistrationBean<MockDispatchFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(
                new MockDispatchFilter(
                        mockPort, registry, bodyReader, templateRenderService, delayScheduler, objectMapper));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.setAsyncSupported(true);
        registration.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST, DispatcherType.ERROR));
        return registration;
    }
}
