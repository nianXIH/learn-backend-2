package com.zzyl.backend2.auth;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@EnableConfigurationProperties(AuthProperties.class)
public class WebMvcConfig implements WebMvcConfigurer {

    private final SignedCookieAuthService authService;
    private final AuthProperties authProperties;

    public WebMvcConfig(SignedCookieAuthService authService, AuthProperties authProperties) {
        this.authService = authService;
        this.authProperties = authProperties;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver(authService, authProperties));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Cookie 会被浏览器自动携带，写操作需要同源校验以防 CSRF
        registry.addInterceptor(new CsrfProtectionInterceptor()).addPathPatterns("/api/**");
    }
}
