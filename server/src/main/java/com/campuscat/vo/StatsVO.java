package com.campuscat.vo;

import lombok.Data;

import java.util.List;

/** 管理端数据看板 */
@Data
public class StatsVO {
    private Long todayCheckins;
    private Long totalCheckins;
    private Long catCount;
    private Long pendingCount;
    private Long pointCount;
    private Long userCount;
    /** 近 7 天打卡趋势 */
    private List<TrendItem> trend;

    @Data
    public static class TrendItem {
        private String date;   // MM-dd
        private Long count;
    }
}
