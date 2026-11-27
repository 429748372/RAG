package com.enterprise.rag.admin.interceptor;

import com.alibaba.fastjson2.JSON;
import com.enterprise.rag.framework.common.exception.GlobalErrorCode;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.common.constant.CommonConstants;
import com.enterprise.rag.common.utils.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * 登录拦截器
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 放行登录接口
        String uri = request.getRequestURI();
        if (uri.contains("/api/login") || uri.contains("/api/register") || uri.startsWith("/static") || uri.equals("/")) {
            return true;
        }

        String token = request.getHeader(CommonConstants.TOKEN_HEADER);
        if (token != null && token.startsWith(CommonConstants.TOKEN_PREFIX)) {
            token = token.substring(CommonConstants.TOKEN_PREFIX.length());
        }

        if (token == null || token.isEmpty()) {
            writeUnauthorized(response, "请先登录");
            return false;
        }

        try {
            if (!JwtUtil.validateToken(token)) {
                writeUnauthorized(response, "登录已过期");
                return false;
            }
            // 将 userId 存入 request
            request.setAttribute("userId", JwtUtil.getUserId(token));
            return true;
        } catch (Exception e) {
            writeUnauthorized(response, "Token无效");
            return false;
        }
    }

    /**
     * 输出未授权响应：同时设置真正的 HTTP 401 状态码与标准业务返回体。
     * <p>HTTP 状态码 401 供网关/前端按标准语义拦截；body 保留 code/message/data
     * 结构，兼容既有按 res.code===401 判断的逻辑。</p>
     */
    private void writeUnauthorized(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(JSON.toJSONString(
                CommonResult.error(GlobalErrorCode.UNAUTHORIZED.getCode(), msg)));
    }
}
