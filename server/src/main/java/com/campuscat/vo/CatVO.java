package com.campuscat.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 猫咪档案 */
@Data
public class CatVO {
    private Long id;
    private String name;
    private String coverImg;
    private List<String> photos;
    private Integer gender;
    private String genderText;
    private String color;
    private String features;
    private String healthStatus;
    private Integer sterilized;
    private String sterilizedText;
    private String haunt;
    private Integer status;
    private String statusText;
    /** 驳回原因（仅本人/管理员可见） */
    private String rejectReason;
    private Long createdBy;
    private LocalDateTime createdAt;
    /** 详情页：关联求助记录 */
    private List<RescueVO> relatedReports;
}
