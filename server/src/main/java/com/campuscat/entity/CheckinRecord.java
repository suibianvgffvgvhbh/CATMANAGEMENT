package com.campuscat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 投喂打卡记录表 */
@Data
@TableName("checkin_record")
public class CheckinRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long pointId;
    private Long userId;
    /** JSON 数组：图片 URL 列表 */
    private String images;
    private String note;
    private BigDecimal lat;
    private BigDecimal lng;
    /** 打卡时与点位的距离（米，服务端计算） */
    private Integer distance;
    /** 0 正常 / 1 用户删除 / 2 管理员删除 */
    private Integer status;
    private LocalDateTime createdAt;
}
