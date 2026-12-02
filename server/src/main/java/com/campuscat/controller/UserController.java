package com.campuscat.controller;

import com.campuscat.common.Result;
import com.campuscat.dto.UserUpdateDTO;
import com.campuscat.security.UserContext;
import com.campuscat.service.AuthService;
import com.campuscat.entity.User;
import com.campuscat.mapper.UserMapper;
import com.campuscat.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 用户接口
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserMapper userMapper;

    /** 我的信息 */
    @GetMapping("/me")
    public Result<UserVO> me() {
        User user = UserContext.require();
        return Result.ok(AuthService.toVO(user));
    }

    /** 更新昵称/头像 */
    @PutMapping("/me")
    public Result<UserVO> updateMe(@Validated @RequestBody UserUpdateDTO dto) {
        User user = UserContext.require();
        if (dto.getNickname() != null && !dto.getNickname().isEmpty()) user.setNickname(dto.getNickname());
        if (dto.getAvatar() != null) user.setAvatar(dto.getAvatar());
        userMapper.updateById(user);
        return Result.ok(AuthService.toVO(user));
    }
}
