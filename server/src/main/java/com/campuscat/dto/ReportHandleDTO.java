package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 管理端处理举报 */
@Data
public class ReportHandleDTO {
    /** 1 已处理 / 2 已忽略 */
    @NotNull(message = "请选择处理结果")
    private Integer status;
    @Size(max = 255, message = "处理结论最长 255 字")
    private String handleResult;
}
