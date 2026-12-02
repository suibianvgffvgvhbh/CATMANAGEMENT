package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/** 猫咪上架/下架/状态调整（管理员） */
@Data
public class CatStatusDTO {
    /** 1 上架 / 3 离校 / 0 待审 / 2 驳回 */
    @NotNull(message = "状态不能为空")
    private Integer status;
}
