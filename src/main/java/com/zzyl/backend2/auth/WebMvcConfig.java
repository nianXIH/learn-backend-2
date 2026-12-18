package com.zzyl.backend2.auth;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@EnableConfigurationProperties(SessionProperties.class)
public class WebMvcConfig implements WebMvcConfigurer {

    private final SessionAuthService sessionAuthService;
    private final SessionProperties sessionProperties;

    public WebMvcConfig(SessionAuthService sessionAuthService, SessionProperties sessionProperties) {
        this.sessionAuthService = sessionAuthService;
        this.sessionProperties = sessionProperties;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver(sessionAuthService, sessionProperties));
    }
}
