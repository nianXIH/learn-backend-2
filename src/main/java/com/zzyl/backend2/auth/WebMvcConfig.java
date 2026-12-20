package com.zzyl.backend2.auth;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Spring MVC 扩展配置：注册 {@link CurrentUserArgumentResolver}，
 * 使所有 Controller 都能通过声明 CurrentUser 参数获得“当前登录用户”。
 * 同时启用 {@link TokenProperties} 配置绑定。
 */
@Configuration
@EnableConfigurationProperties(TokenProperties.class)
public class WebMvcConfig implements WebMvcConfigurer {

    private final TokenAuthService tokenAuthService;

    public WebMvcConfig(TokenAuthService tokenAuthService) {
        this.tokenAuthService = tokenAuthService;
    }

    /** 把自定义参数解析器加入 Spring MVC 的解析器链 */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver(tokenAuthService));
    }
}
