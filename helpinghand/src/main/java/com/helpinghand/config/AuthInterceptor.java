package com.helpinghand.config;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.TokenStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 演示版登录拦截器：解析 token 得到当前用户，未登录时使用演示账号。
 * 不做权限拦截，保证前端所有页面都能正常取数。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenStore tokenStore;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String authorization = request.getHeader("Authorization");
        String userId = null;
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7);
            userId = tokenStore.resolve(token);
            request.setAttribute("token", token);
        }
        if (userId == null) {
            userId = request.getHeader("X-User-Id");
        }
        CurrentUser.set(userId == null || userId.isBlank() ? CurrentUser.DEMO_USER_ID : userId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        CurrentUser.clear();
    }
}
