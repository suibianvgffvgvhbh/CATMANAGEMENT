package com.campuscat.vo;

import lombok.Data;

/** 用户信息（脱敏，openid 不出后端） */
@Data
public class UserVO {
    private Long id;
    private String nickname;
    private String avatar;
    /** 0 普通 / 1 管理员 */
    private Integer role;
}
