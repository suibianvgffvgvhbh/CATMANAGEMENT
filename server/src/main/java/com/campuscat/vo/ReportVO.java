package com.campuscat.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** UGC 内容举报 */
@Data
public class ReportVO {
    private Long id;
    private Long reporterId;
    private String reporterNickname;
    private Integer targetType;
    private String targetTypeText;
    private Long targetId;
    private String targetTitle;
    private String reason;
    private Integer status;
    private String statusText;
    private String handleResult;
    private String timeText;
    private LocalDateTime createdAt;
}
