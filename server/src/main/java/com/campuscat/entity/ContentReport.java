package com.campuscat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** UGC 内容举报表（V2 新增） */
@Data
@TableName("content_report")
public class ContentReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reporterId;
    /** 1 猫咪档案 / 2 打卡记录 / 3 求助上报 */
    private Integer targetType;
    private Long targetId;
    private String reason;
    /** 0 待处理 / 1 已处理 / 2 已忽略 */
    private Integer status;
    private Long handlerId;
    private String handleResult;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
