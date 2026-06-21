package com.mockboard.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * springdoc-openapi v3 metadata (D-06). Path shapes are generated from {@code @RestController}
 * annotations — no hand-maintained OpenAPI yaml (## Don't Hand-Roll).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI mockBoardOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("mock-board API")
                        .version("v1")
                        .description("第三方接口模拟与响应服务 — 管理 API"));
    }
}
