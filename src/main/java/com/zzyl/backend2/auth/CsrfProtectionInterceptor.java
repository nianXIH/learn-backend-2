package com.zzyl.backend2.auth;

import com.zzyl.backend2.common.BusinessException;
import com.zzyl.backend2.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.URI;
import java.util.Set;

/**
 * CSRF defense for cookie-based authentication.
 * Rejects cross-site state-changing requests by comparing Origin (or Referer) with the request's own origin.
 * Requests without browser origin headers (curl, server-to-server) are allowed; SameSite=Strict cookies
 * provide an additional layer of protection in modern browsers.
 */
public class CsrfProtectionInterceptor implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SAFE_METHODS.contains(request.getMethod())) {
            return true;
        }
        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            origin = originOf(request.getHeader("Referer"));
        }
        if (origin != null && !isSameOrigin(request, origin)) {
            throw new BusinessException(ErrorCode.CSRF_REJECTED, "Cross-site request rejected");
        }
        return true;
    }

    private String originOf(String referer) {
        if (referer == null || referer.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(referer);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return "null";
            }
            return uri.getScheme() + "://" + uri.getHost()
                    + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
        } catch (IllegalArgumentException e) {
            return "null";
        }
    }

    private boolean isSameOrigin(HttpServletRequest request, String origin) {
        if ("null".equals(origin)) {
            return false;
        }
        try {
            URI uri = URI.create(origin);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return false;
            }
            if (!uri.getScheme().equalsIgnoreCase(request.getScheme())) {
                return false;
            }
            if (!uri.getHost().equalsIgnoreCase(request.getServerName())) {
                return false;
            }
            int originPort = uri.getPort() == -1 ? defaultPort(uri.getScheme()) : uri.getPort();
            int requestPort = request.getServerPort() == -1
                    ? defaultPort(request.getScheme())
                    : request.getServerPort();
            return originPort == requestPort;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private int defaultPort(String scheme) {
        return "https".equalsIgnoreCase(scheme) ? 443 : 80;
    }
}
