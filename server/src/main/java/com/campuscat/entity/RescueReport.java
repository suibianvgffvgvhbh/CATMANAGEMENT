package com.campuscat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 求助上报表（伤病求助，先审后显） */
@Data
@TableName("rescue_report")
public class RescueReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reporterId;
    /** 可选关联猫咪 */
    private Long catId;
    /** 可选关联投喂点位（V2 新增） */
    private Long pointId;
    private String description;
    /** JSON 数组：现场照片 */
    private String images;
    private BigDecimal lat;
    private BigDecimal lng;
    private String addressDesc;
    /** 上报人联系方式（V2 新增，可选） */
    private String contact;
    /** 0 一般 / 1 紧急 / 2 危急 */
    private Integer urgency;
    /** 0 待审核 / 1 处理中 / 2 已解决 / 3 已驳回 */
    private Integer status;
    private Long handlerId;
    private String handleResult;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
