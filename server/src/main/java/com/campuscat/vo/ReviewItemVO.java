package com.campuscat.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 审核中心列表项（多态：上报/档案） */
@Data
public class ReviewItemVO {
    /** 1 求助上报 / 2 猫咪档案 */
    private Integer targetType;
    private String typeText;
    private Long targetId;
    private String title;
    private String summary;
    private List<String> images;
    private Integer urgency;
    private String urgencyText;
    private String reporterNickname;
    private Integer status;
    private String statusText;
    private String timeText;
    private LocalDateTime createdAt;
}
