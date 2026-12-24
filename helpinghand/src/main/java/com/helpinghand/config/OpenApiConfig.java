package com.helpinghand.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI 文档配置。
 * 访问路径固定为 /swagger-ui.html，端口随 server.port 变化：
 * 原 http://localhost:8080/swagger-ui.html → 现 http://localhost:8081/swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI helpingHandOpenApi() {
        return new OpenAPI().info(new Info()
                .title("搭把手 · 互帮互助平台 API")
                .description("课程演示项目后端接口：用户、悬赏、智能匹配、订单、评价、消息、管理端")
                .version("1.0.0"));
    }
}
