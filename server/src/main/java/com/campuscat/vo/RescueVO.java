package com.campuscat.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 求助上报 */
@Data
public class RescueVO {
    private Long id;
    private Long catId;
    private String catName;
    private Long pointId;
    private String pointName;
    private String description;
    private List<String> images;
    private String addressDesc;
    private String contact;
    private Integer urgency;
    private String urgencyText;
    private Integer status;
    private String statusText;
    private String handleResult;
    /** 驳回原因 */
    private String rejectReason;
    private String reporterNickname;
    private String timeText;
    private LocalDateTime createdAt;
}
