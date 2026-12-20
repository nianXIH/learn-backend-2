package com.zzyl.backend2;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 应用入口：Spring Boot 启动类。
 * <p>
 * 组件扫描范围为 com.zzyl.backend2 及其子包（auth / user / todo / common）。
 * 启动后监听 8083 端口：/api/** 为 REST 接口，/ 为静态网页（static/index.html），
 * /swagger-ui.html 为交互式接口文档。启动前需准备 MySQL 与 AUTH_TOKEN_SECRET 环境变量。
 */
@SpringBootApplication
public class Backend2Application {

    public static void main(String[] args) {
        SpringApplication.run(Backend2Application.class, args);
    }
}
