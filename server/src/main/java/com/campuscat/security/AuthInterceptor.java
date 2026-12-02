package com.campuscat.security;

import com.campuscat.common.BizException;
import com.campuscat.common.Result;
import com.campuscat.entity.User;
import com.campuscat.mapper.UserMapper;
import com.campuscat.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 鉴权拦截器：
 * 1. 解析 Authorization: Bearer <token>，有效则注入 UserContext（无效/无 token 不拦截，由业务自行决定）
 * 2. 命中 @RequireAdmin 的方法：未登录 40100 / 非管理员 40300 / 被封禁 40300
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                Claims claims = jwtUtil.parse(token);
                if ("access".equals(jwtUtil.getType(claims))) {
                    Long uid = jwtUtil.getUserId(claims);
                    User user = userMapper.selectById(uid);
                    if (user != null) {
                        UserContext.set(user);
                    }
                }
            } catch (Exception e) {
                // token 无效/过期：若是管理接口或后续 require() 会再次拦截，这里先放行
                log.debug("token 解析失败: {}", e.getMessage());
            }
        }

        if (handler instanceof HandlerMethod) {
            HandlerMethod hm = (HandlerMethod) handler;
            boolean needAdmin = hm.getMethodAnnotation(RequireAdmin.class) != null;
            if (needAdmin) {
                User user = UserContext.get();
                if (user == null) {
                    writeError(response, BizException.notLogin());
                    return false;
                }
                if (user.getStatus() != null && user.getStatus() == 1) {
                    writeError(response, BizException.forbidden("账号已被禁用"));
                    return false;
                }
                if (user.getRole() == null || user.getRole() != 1) {
                    writeError(response, BizException.forbidden());
                    return false;
                }
            }
        }
        return true;
    }

    private void writeError(HttpServletResponse response, BizException e) throws Exception {
        response.setStatus(200);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(e)));
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
