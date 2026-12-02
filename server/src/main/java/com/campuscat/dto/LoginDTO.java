package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/** 登录请求 */
@Data
public class LoginDTO {
    @NotBlank(message = "登录凭证 code 不能为空")
    private String code;
    /** 可选：首次登录补全资料 */
    private String nickname;
    private String avatar;
}
