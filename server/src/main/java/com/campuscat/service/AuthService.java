package com.campuscat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campuscat.common.BizException;
import com.campuscat.config.WxService;
import com.campuscat.dto.LoginDTO;
import com.campuscat.entity.User;
import com.campuscat.mapper.UserMapper;
import com.campuscat.util.JwtUtil;
import com.campuscat.vo.LoginVO;
import com.campuscat.vo.UserVO;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 认证服务：微信登录 + token 签发/刷新
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final WxService wxService;

    public LoginVO login(LoginDTO dto) {
        String openid = wxService.code2openid(dto.getCode());
        if (openid == null) {
            throw BizException.param("微信登录失败，请重试");
        }

        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getOpenid, openid));
        if (user == null) {
            // 首次登录自动注册（最小必要原则：不强制收集资料）
            user = new User();
            user.setOpenid(openid);
            user.setNickname(dto.getNickname() == null || dto.getNickname().isEmpty()
                    ? "爱心同学" + openid.substring(Math.max(0, openid.length() - 4)) : dto.getNickname());
            user.setAvatar(dto.getAvatar() == null ? "" : dto.getAvatar());
            user.setRole(0);
            user.setStatus(0);
            user.setCreatedAt(LocalDateTime.now());
            userMapper.insert(user);
            log.info("新用户注册: id={}, openid={}", user.getId(), openid);
        } else {
            if (user.getStatus() != null && user.getStatus() == 1) {
                throw BizException.forbidden("账号已被禁用，请联系管理员");
            }
            // 登录时顺带补全资料（用户主动填写才更新）
            boolean changed = false;
            if (dto.getNickname() != null && !dto.getNickname().isEmpty()) { user.setNickname(dto.getNickname()); changed = true; }
            if (dto.getAvatar() != null && !dto.getAvatar().isEmpty()) { user.setAvatar(dto.getAvatar()); changed = true; }
            if (changed) userMapper.updateById(user);
        }

        return buildLoginVO(user);
    }

    public LoginVO refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtUtil.parse(refreshToken);
        } catch (Exception e) {
            throw BizException.tokenExpired();
        }
        if (!"refresh".equals(jwtUtil.getType(claims))) {
            throw BizException.tokenExpired();
        }
        Long uid = jwtUtil.getUserId(claims);
        User user = userMapper.selectById(uid);
        if (user == null || (user.getStatus() != null && user.getStatus() == 1)) {
            throw BizException.tokenExpired();
        }
        return buildLoginVO(user);
    }

    private LoginVO buildLoginVO(User user) {
        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtil.generateAccessToken(user.getId(), user.getRole()));
        vo.setRefreshToken(jwtUtil.generateRefreshToken(user.getId(), user.getRole()));
        vo.setUserInfo(toVO(user));
        return vo;
    }

    public static UserVO toVO(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setRole(user.getRole());
        return vo;
    }
}
