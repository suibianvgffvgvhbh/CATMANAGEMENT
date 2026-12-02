package com.campuscat.util;

/**
 * 地理工具：Haversine 公式计算两点球面距离（米）
 * 坐标系统一 gcj02（微信地图坐标系）
 */
public class GeoUtil {

    private static final double EARTH_RADIUS = 6371000.0; // 地球半径（米）

    public static int haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);
        double a = radLat1 - radLat2;
        double b = Math.toRadians(lng1) - Math.toRadians(lng2);
        double s = 2 * Math.asin(Math.sqrt(
                Math.pow(Math.sin(a / 2), 2)
                        + Math.cos(radLat1) * Math.cos(radLat2) * Math.pow(Math.sin(b / 2), 2)));
        return (int) Math.round(s * EARTH_RADIUS);
    }

    /** 距离友好展示：850m / 1.2km */
    public static String distanceText(Integer meters) {
        if (meters == null) return "";
        if (meters < 1000) return meters + "m";
        return String.format("%.1fkm", meters / 1000.0);
    }
}
