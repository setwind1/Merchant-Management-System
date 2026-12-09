package team1.merchant.common.util;

/**
 * 地理距离工具（Haversine）。
 *
 * <p>50 家商家、单次请求几十个点的规模，本地计算比调地图接口更稳（技术设计 8.2）。</p>
 */
public final class GeoUtils {

    private static final double EARTH_RADIUS_METERS = 6_371_000D;

    private GeoUtils() {
    }

    /**
     * @return 两点距离（米）；任一坐标为 null 时返回 {@link Double#NaN}
     */
    public static double distanceMeters(double lat1, double lng1, Double lat2, Double lng2) {
        if (lat2 == null || lng2 == null) {
            return Double.NaN;
        }
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(radLat1) * Math.cos(radLat2) * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a));
    }
}
