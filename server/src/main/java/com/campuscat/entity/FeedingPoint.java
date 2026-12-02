package com.campuscat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 投喂点位表 */
@Data
@TableName("feeding_point")
public class FeedingPoint {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String description;
    /** gcj02 坐标 */
    private BigDecimal lat;
    private BigDecimal lng;
    private String coverImg;
    /** 0 在用 / 1 已下线 */
    private Integer status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
