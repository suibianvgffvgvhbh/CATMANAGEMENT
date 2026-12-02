package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/** 打卡提交 */
@Data
public class CheckinCreateDTO {
    @NotNull(message = "点位不能为空")
    private Long pointId;
    @Size(max = 9, message = "最多上传 9 张图片")
    private List<String> images;
    @Size(max = 255, message = "备注最长 255 字")
    private String note;
    @NotNull(message = "打卡位置不能为空")
    private BigDecimal lat;
    @NotNull(message = "打卡位置不能为空")
    private BigDecimal lng;
}
