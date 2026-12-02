package com.campuscat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 流浪猫咪档案表（先审后显） */
@Data
@TableName("cat")
public class Cat {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String coverImg;
    /** JSON 数组：相册 */
    private String photos;
    /** 0 未知 / 1 弟弟 / 2 妹妹 */
    private Integer gender;
    private String color;
    private String features;
    private String healthStatus;
    /** 0 未知 / 1 已绝育 / 2 未绝育 */
    private Integer sterilized;
    /** 常出没地点 */
    private String haunt;
    /** 0 待审 / 1 已上架 / 2 已驳回 / 3 已离校 */
    private Integer status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
