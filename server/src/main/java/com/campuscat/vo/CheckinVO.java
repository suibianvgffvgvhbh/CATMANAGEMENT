package com.campuscat.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 打卡记录 */
@Data
public class CheckinVO {
    private Long id;
    private Long pointId;
    private String pointName;
    private Long userId;
    private String userNickname;
    private String userAvatar;
    private List<String> images;
    private String note;
    private Integer distance;
    private String timeText;
    private LocalDateTime createdAt;
}
