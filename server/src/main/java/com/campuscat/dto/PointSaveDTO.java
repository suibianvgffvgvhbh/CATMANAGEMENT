package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/** 点位新建/编辑（管理员） */
@Data
public class PointSaveDTO {
    @NotBlank(message = "点位名称不能为空")
    @Size(max = 64, message = "点位名称最长 64 字")
    private String name;
    @Size(max = 512, message = "点位说明最长 512 字")
    private String description;
    @NotNull(message = "纬度不能为空")
    @DecimalMin(value = "-90", message = "纬度非法") @DecimalMax(value = "90", message = "纬度非法")
    private BigDecimal lat;
    @NotNull(message = "经度不能为空")
    @DecimalMin(value = "-180", message = "经度非法") @DecimalMax(value = "180", message = "经度非法")
    private BigDecimal lng;
    @Size(max = 512, message = "封面地址过长")
    private String coverImg;
}
