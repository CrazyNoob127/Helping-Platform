package com.helpinghand.common;

/**
 * 当前登录用户上下文。
 * 演示项目不做复杂鉴权：请求头带有效 token 时取真实用户，否则回退到演示账号。
 */
public final class CurrentUser {

    public static final String DEMO_USER_ID = "U2026001";

    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static void set(String userId) {
        HOLDER.set(userId);
    }

    public static String get() {
        String userId = HOLDER.get();
        return userId == null ? DEMO_USER_ID : userId;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
