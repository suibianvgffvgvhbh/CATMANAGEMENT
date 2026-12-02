package com.campuscat.util;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 展示文案工具：状态映射 + 友好时间
 */
public class TextUtil {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static String timeText(LocalDateTime time) {
        if (time == null) return "";
        Duration d = Duration.between(time, LocalDateTime.now());
        long minutes = d.toMinutes();
        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + "分钟前";
        long hours = d.toHours();
        if (hours < 24) return hours + "小时前";
        long days = d.toDays();
        if (days < 30) return days + "天前";
        return time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }

    public static String fmt(LocalDateTime time) {
        return time == null ? "" : time.format(FMT);
    }

    public static String genderText(Integer g) {
        if (g == null) return "未知";
        switch (g) { case 1: return "弟弟"; case 2: return "妹妹"; default: return "未知"; }
    }

    public static String sterilizedText(Integer s) {
        if (s == null) return "未知";
        switch (s) { case 1: return "已绝育"; case 2: return "未绝育"; default: return "未知"; }
    }

    public static String urgencyText(Integer u) {
        if (u == null) return "一般";
        switch (u) { case 1: return "紧急"; case 2: return "危急"; default: return "一般"; }
    }

    public static String catStatusText(Integer s) {
        if (s == null) return "待审核";
        switch (s) { case 1: return "已上架"; case 2: return "已驳回"; case 3: return "已离校"; default: return "待审核"; }
    }

    public static String rescueStatusText(Integer s) {
        if (s == null) return "待审核";
        switch (s) { case 1: return "处理中"; case 2: return "已解决"; case 3: return "已驳回"; default: return "待审核"; }
    }
}
