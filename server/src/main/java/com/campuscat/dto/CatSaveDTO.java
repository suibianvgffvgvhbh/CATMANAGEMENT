package com.campuscat.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.List;

/** 猫咪档案新建/编辑 */
@Data
public class CatSaveDTO {
    @NotBlank(message = "猫咪名字不能为空")
    @Size(max = 32, message = "名字最长 32 字")
    private String name;
    @Size(max = 512, message = "主图地址过长")
    private String coverImg;
    @Size(max = 9, message = "相册最多 9 张")
    private List<String> photos;
    /** 0 未知 / 1 弟弟 / 2 妹妹 */
    private Integer gender;
    @Size(max = 16, message = "毛色最长 16 字")
    private String color;
    @Size(max = 255, message = "外貌特征最长 255 字")
    private String features;
    @Size(max = 64, message = "健康状况最长 64 字")
    private String healthStatus;
    /** 0 未知 / 1 已绝育 / 2 未绝育 */
    private Integer sterilized;
    @Size(max = 128, message = "出没地点最长 128 字")
    private String haunt;
}
