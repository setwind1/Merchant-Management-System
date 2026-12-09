package team1.merchant.shop.dto;

/**
 * 扫码结果（3.7）。
 *
 * @param withinRange    是否在商家 500 米范围内（BR-26）
 * @param distanceMeters 距离；未授权定位时为 null
 */
public record ScanResultView(
        Long merchantId,
        String shopName,
        boolean withinRange,
        Double distanceMeters,
        String message
) {
}
