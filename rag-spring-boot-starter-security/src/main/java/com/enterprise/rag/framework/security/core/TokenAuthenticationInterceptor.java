package com.enterprise.rag.framework.security.core;

import com.alibaba.fastjson2.JSON;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.framework.security.config.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * Token 鉴权拦截器（starter 版，替代业务模块里的 AuthInterceptor）。
 * <p>职责：放行白名单路径 → 提取并校验 Bearer Token → 填充 {@link SecurityContext}；
 * 未登录/过期/无效统一返回真 HTTP 401 + 标准 {@link CommonResult}。</p>
 */
public class TokenAuthenticationInterceptor implements HandlerInterceptor {

    private final SecurityProperties properties;
    private final JwtTokenService tokenService;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public TokenAuthenticationInterceptor(SecurityProperties properties, JwtTokenService tokenService) {
        this.properties = properties;
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();

        // 1. 白名单放行
        if (isPermitted(uri)) {
            return true;
        }

        // 2. 提取 Token
        String token = request.getHeader(properties.getHeader());
        if (token != null && token.startsWith(properties.getPrefix())) {
            token = token.substring(properties.getPrefix().length());
        }
        if (token == null || token.isEmpty()) {
            writeUnauthorized(response, "请先登录");
            return false;
        }

        // 3. 校验并填充上下文
        try {
            if (!tokenService.validateToken(token)) {
                writeUnauthorized(response, "登录已过期");
                return false;
            }
            LoginUser loginUser = tokenService.getLoginUser(token);
            SecurityContext.setLoginUser(loginUser);
            // 兼容旧代码：仍向 request 写入 userId
            request.setAttribute("userId", loginUser.getUserId());
            return true;
        } catch (Exception e) {
            writeUnauthorized(response, "Token无效");
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 必须清理，防止线程池复用串号
        SecurityContext.clear();
    }

    private boolean isPermitted(String uri) {
        if (properties.getPermitAll() == null) {
            return false;
        }
        for (String pattern : properties.getPermitAll()) {
            if (pathMatcher.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    private void writeUnauthorized(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(JSON.toJSONString(CommonResult.error(HttpStatus.UNAUTHORIZED.value(), msg)));
    }
}
