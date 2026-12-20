package com.zzyl.backend2.auth;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import com.zzyl.backend2.common.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * 把“当前登录用户”注入 Controller 方法参数的解析器。
 * <p>
 * Controller 方法只要声明 {@link CurrentUser} 类型的参数，Spring MVC 就会调用本类：
 * 从请求头取 Bearer Token -> 交给 {@link TokenAuthService} 校验 -> 成功则注入用户 id，
 * 失败则抛 {@code UNAUTHORIZED}（401）。因此 Controller 不需要自己写认证代码，
 * 也不能信任客户端传来的 userId。
 */
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    private final TokenAuthService tokenAuthService;

    public CurrentUserArgumentResolver(TokenAuthService tokenAuthService) {
        this.tokenAuthService = tokenAuthService;
    }

    /** 只处理类型为 CurrentUser 的参数，其他参数交给 Spring 默认解析器 */
    @Override
    public boolean supportsParameter(MethodParameter  parameter) {
        return CurrentUser.class.equals(parameter.getParameterType());
    }

    /** 认证失败统一抛 401，由 GlobalExceptionHandler 转成标准错误响应 */
    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        String token = BearerTokens.extract(request);
        return tokenAuthService.authenticate(token)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "Authentication required"));
    }
}
