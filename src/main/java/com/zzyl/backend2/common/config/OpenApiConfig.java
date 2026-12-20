package com.zzyl.backend2.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI 配置（Bonus 交互式接口文档）。
 * <p>
 * 全局 {@code bearerAuth} 安全方案只是告诉 Swagger UI 为受保护接口自动携带 Authorization 头；
 * 真正的认证仍由 {@code CurrentUserArgumentResolver} 在服务端强制执行。
 * 公开接口（注册/登录）通过 {@code @SecurityRequirements} 清空该要求。
 */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI backend2OpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("backend2 API")
                        .description("learn-backend 第二轮：TodoList、用户域与 JWT Access Token 认证接口。"
                                + "受保护接口需先调用 POST /api/auth/login 获取 accessToken，"
                                + "再点击右上角 Authorize 填入即可调试（无需手写 Bearer 前缀）。")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(BEARER_AUTH,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("登录返回的 accessToken")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
