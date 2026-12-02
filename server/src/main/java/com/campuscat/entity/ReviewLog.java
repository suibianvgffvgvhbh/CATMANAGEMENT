package com.campuscat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 审核记录表（多态关联，审计留痕） */
@Data
@TableName("review_log")
public class ReviewLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long adminId;
    /** 1 上报 / 2 档案 / 3 打卡 */
    private Integer targetType;
    private Long targetId;
    /** 1 通过 / 2 驳回 / 3 删除 */
    private Integer action;
    private String reason;
    private LocalDateTime createdAt;
}
