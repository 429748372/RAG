package com.enterprise.rag.framework.security.core;

/**
 * 基于 ThreadLocal 的登录用户上下文。
 * <p>请求进入时由鉴权拦截器 {@code set}，业务任意层可 {@link #getLoginUser()} 获取；
 * 请求结束必须 {@link #clear()}，避免线程池复用导致的用户串号。</p>
 */
public final class SecurityContext {

    private static final ThreadLocal<LoginUser> CONTEXT = new ThreadLocal<>();

    private SecurityContext() {}

    public static void setLoginUser(LoginUser user) {
        CONTEXT.set(user);
    }

    public static LoginUser getLoginUser() {
        return CONTEXT.get();
    }

    public static Long getUserId() {
        LoginUser user = CONTEXT.get();
        return user == null ? null : user.getUserId();
    }

    public static String getUsername() {
        LoginUser user = CONTEXT.get();
        return user == null ? null : user.getUsername();
    }

    public static void clear() {
        CONTEXT.remove();
    }
}
