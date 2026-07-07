package com.aethel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置。
 *
 * <p>前端构建产物由 run.bat 复制到 classpath:/static/ 目录下，
 * Spring Boot 自动提供，无需额外配置。
 * 本类仅保留以备后续扩展。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 全部交由 Spring Boot 默认静态资源处理（classpath:/static/）
        // run.bat 构建前端后自动复制到 backend/src/main/resources/static/ 下
    }
}