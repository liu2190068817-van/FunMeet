package com.example.activityplatform.common.context;

/**
 * 基于 ThreadLocal 的请求级用户上下文持有者。
 */
public final class UserContextHolder {

    private static final ThreadLocal<UserContext> HOLDER = new ThreadLocal<>();

    private UserContextHolder() {
    }

    /**
     * 绑定当前线程的用户上下文。
     */
    public static void set(UserContext context) {
        HOLDER.set(context);
    }

    /**
     * 获取当前线程的用户上下文。
     */
    public static UserContext get() {
        return HOLDER.get();
    }

    /**
     * 获取当前已认证用户 ID，未绑定时返回 null。
     */
    public static Long getUserId() {
        UserContext context = HOLDER.get();
        return context == null ? null : context.getUserId();
    }

    /**
     * 获取当前已认证用户角色编码，未绑定时返回 null。
     */
    public static String getRoleCode() {
        UserContext context = HOLDER.get();
        return context == null ? null : context.getRoleCode();
    }

    /**
     * 清理当前线程的用户上下文，防止线程池复用泄漏。
     */
    public static void clear() {
        HOLDER.remove();
    }
}
