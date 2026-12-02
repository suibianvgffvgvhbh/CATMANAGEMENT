package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/** 刷新 token */
@Data
public class RefreshDTO {
    @NotBlank(message = "refreshToken 不能为空")
    private String refreshToken;
}
