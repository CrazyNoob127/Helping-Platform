package com.helpinghand.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 跨域与拦截器配置。
 * 前端开发端口：原 5173 → 现 5174（Vite 代理把 /api 转发到这里，本可同源，
 * 但保留白名单以支持前端直连后端调试）。
 * 白名单可通过 app.cors.allowed-origin-patterns 配置，换端口时只改 application.yml。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    /**
     * 允许的前端来源：本地调试（localhost / 127.0.0.1 任意端口）+ 局域网开发访问
     * （手机与电脑同一 Wi-Fi 时，通过电脑局域网 IP:5174 访问，Origin 为 http://10.x.x.x:5174 等）。
     */
    @Value("${app.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*,http://192.168.*.*:*,http://10.*.*.*:*,http://172.*.*.*:*}")
    private String[] allowedOriginPatterns;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                // 概览接口对外公开：登录页尚未登录时也要展示真实统计
                // 会话校验由接口自行读取 Authorization；视障免登录发布接口凭匿名凭证访问，不走登录拦截
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/register",
                        "/api/auth/session",
                        "/api/overview",
                        "/api/accessible/**"
                );
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOriginPatterns)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
