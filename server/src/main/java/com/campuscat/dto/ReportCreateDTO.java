package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 提交 UGC 内容举报 */
@Data
public class ReportCreateDTO {
    /** 1 猫咪档案 / 2 打卡记录 / 3 求助上报 */
    @NotNull(message = "请选择举报对象类型")
    private Integer targetType;
    @NotNull(message = "缺少举报对象")
    private Long targetId;
    @NotBlank(message = "请填写举报理由")
    @Size(min = 5, max = 200, message = "举报理由需 5~200 字")
    private String reason;
}
