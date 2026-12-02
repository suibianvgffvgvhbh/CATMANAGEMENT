package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.LoginDTO;
import com.campuscat.dto.RefreshDTO;
import com.campuscat.service.AuthService;
import com.campuscat.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 认证接口
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** 微信登录：body {code, nickname?, avatar?} */
    @PostMapping("/login")
    public Result<LoginVO> login(@Validated @RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }

    /** 刷新 token */
    @PostMapping("/refresh")
    public Result<LoginVO> refresh(@Validated @RequestBody RefreshDTO dto) {
        return Result.ok(authService.refresh(dto.getRefreshToken()));
    }
}
