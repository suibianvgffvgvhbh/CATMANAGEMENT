package com.campuscat.security;

import com.campuscat.common.BizException;
import com.campuscat.entity.User;

/**
 * 当前登录用户上下文（ThreadLocal，由 AuthInterceptor 注入与清理）
 */
public class UserContext {

    private static final ThreadLocal<User> HOLDER = new ThreadLocal<>();

    public static void set(User user) {
        HOLDER.set(user);
    }

    public static User get() {
        return HOLDER.get();
    }

    /** 必须登录：未登录抛 40100 */
    public static User require() {
        User u = HOLDER.get();
        if (u == null) throw BizException.notLogin();
        return u;
    }

    /** 必须管理员：否则抛 40300 */
    public static User requireAdmin() {
        User u = require();
        if (u.getRole() == null || u.getRole() != 1) throw BizException.forbidden();
        return u;
    }

    public static boolean isAdmin() {
        User u = HOLDER.get();
        return u != null && u.getRole() != null && u.getRole() == 1;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
