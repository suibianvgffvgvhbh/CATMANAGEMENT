package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * 求助上报提交。
 * 字段名与小程序端 packageDetail/pages/rescue 保持一致：
 * catId / pointId / description / images / lat / lng / addressDesc / contact / urgency
 * urgency 取值 0 一般 / 1 紧急 / 2 危急（与 TextUtil.urgencyText 及表注释一致）。
 */
@Data
public class RescueCreateDTO {
    /** 可选关联猫咪 */
    private Long catId;
    /** 可选关联投喂点位 */
    private Long pointId;
    @NotBlank(message = "请描述猫咪的伤病情况")
    @Size(max = 500, message = "描述最长 500 字")
    private String description;
    @Size(max = 9, message = "最多上传 9 张图片")
    private List<String> images;
    @NotNull(message = "请获取位置信息")
    private BigDecimal lat;
    @NotNull(message = "请获取位置信息")
    private BigDecimal lng;
    @Size(max = 128, message = "位置描述最长 128 字")
    private String addressDesc;
    @Size(max = 64, message = "联系方式最长 64 字")
    private String contact;
    /** 0 一般 / 1 紧急 / 2 危急 */
    @NotNull(message = "请选择紧急程度")
    private Integer urgency;
}
