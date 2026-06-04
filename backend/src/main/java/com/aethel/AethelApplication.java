package com.aethel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 《以太伙伴 Aethel》后端入口
 *
 * <p>基于 Spring Boot 3.2 + Java 17 构建，采用单体前后端分离架构。
 * 核心功能包括：用户认证、AI 对话规划、番茄钟、Todo 待办、数据统计等。
 *
 * <p>启动方式：
 * <pre>
 * cd backend
 * ./mvnw spring-boot:run
 * </pre>
 *
 * @see com.aethel.config.SecurityConfig
 * @see com.aethel.controller.AuthController
 */
@SpringBootApplication
public class AethelApplication {
    public static void main(String[] args) {
        SpringApplication.run(AethelApplication.class, args);
    }
}