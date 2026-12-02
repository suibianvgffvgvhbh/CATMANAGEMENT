package com.campuscat.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 投喂点位 */
@Data
public class PointVO {
    private Long id;
    private String name;
    private String description;
    private String coverImg;
    private BigDecimal lat;
    private BigDecimal lng;
    private Integer status;
    /** 与请求坐标的距离（米），无坐标时为 null */
    private Integer distance;
    private String distanceText;
    private Integer todayCount;
    /** 详情页：近期打卡动态 */
    private List<CheckinVO> recentCheckins;
}
