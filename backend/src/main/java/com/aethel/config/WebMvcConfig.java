package com.aethel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * Web MVC 配置 — 开发环境下将前端构建产物提供给后端。
 *
 * <p>当 {@code frontend-vue/dist/} 目录存在时，后端 8080 端口直接提供前端页面。
 * 这样双击 {@code run.bat} 即可同时跑前后端，无需单独启动 Vite 开发服务器。</p>
 *
 * <p>Spring Boot 默认从 {@code classpath:/static/} 加载，此处额外添加
 * {@code file:./frontend-vue/dist/} 作为静态资源来源，优先级高于 classpath。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path distPath = findDistPath();
        if (distPath != null) {
            // Spring Boot 默认静态路径 classpath:/static/ 保留，
            // 额外添加 file:./frontend-vue/dist/ 使其在开发期被后端直接提供
            registry.addResourceHandler("/**")
                    .addResourceLocations(distPath.toUri().toString(), "classpath:/static/")
                    .resourceChain(false);
            System.out.println("[WebMvc] 前端静态资源目录: " + distPath.toAbsolutePath());
        }
    }

    private Path findDistPath() {
        Path dir = Path.of("").toAbsolutePath();
        for (int i = 0; i < 5; i++) {
            Path candidate = dir.resolve("frontend-vue/dist");
            if (candidate.toFile().isDirectory()) {
                return candidate;
            }
            dir = dir.getParent();
            if (dir == null) break;
        }
        return null;
    }
}