package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 更新求助处理状态（管理员） */
@Data
public class RescueStatusDTO {
    /** 1 处理中 / 2 已解决 */
    @NotNull(message = "状态不能为空")
    private Integer status;
    @Size(max = 255, message = "处理结果最长 255 字")
    private String handleResult;
}
