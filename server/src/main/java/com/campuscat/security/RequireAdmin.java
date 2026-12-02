package com.campuscat.security;

import java.lang.annotation.*;

/**
 * 标记需要管理员权限的接口方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireAdmin {
}
