package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/** 更新我的资料 */
@Data
public class UserUpdateDTO {
    @Size(max = 32, message = "昵称最长 32 字")
    private String nickname;
    @Size(max = 512, message = "头像地址过长")
    private String avatar;
}
