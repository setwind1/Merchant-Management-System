package team1.merchant.shop.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户端商家详情（3.2.5 表 10 的头部、位置区与队列区）。
 *
 * <p>队列区数据来自订单模块的队列端口（只算线上单，等待含到店单）。</p>
 */
public record MerchantDetailResponse(
        Long id,
        String shopName,
        String avatar,
        String categoryCode,
        String areaCode,
        String status,
        String intro,
        String contactPhone,
        String locationAddress,
        BigDecimal locationLng,
        BigDecimal locationLat,
        String stallMark,
        LocalDateTime locationUpdateTime,
        boolean locationStale,
        Double distanceMeters,
        Integer queueCount,
        Integer waitMinutes,
        LocalDateTime estimatedPickupTime
) {
}
