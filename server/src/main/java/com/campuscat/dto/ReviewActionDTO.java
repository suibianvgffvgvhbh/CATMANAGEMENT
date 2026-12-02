package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** 审核动作：APPROVE 通过 / REJECT 驳回 / DELETE 删除 */
@Data
public class ReviewActionDTO {
    @NotBlank(message = "action 不能为空")
    private String action;
    @Size(max = 255, message = "原因最长 255 字")
    private String reason;
}
