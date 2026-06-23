package com.mockboard.dispatch;

import com.mockboard.engine.routing.RouteRegistry;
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
    public FilterRegistrationBean<MockDispatchFilter> mockDispatchFilter(
            @Value("${mock.port:8081}") int mockPort,
            RouteRegistry registry,
            ObjectMapper objectMapper) {
        FilterRegistrationBean<MockDispatchFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new MockDispatchFilter(mockPort, registry, objectMapper));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST, DispatcherType.ERROR));
        return registration;
    }
}
