package team1.merchant.shop.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 商家档案视图（商家端“我的店铺”与入驻审核页共用）。
 */
public record ShopProfileResponse(
        Long id,
        String shopName,
        String avatar,
        String categoryCode,
        String areaCode,
        String intro,
        String operatorName,
        String contactPhone,
        String locationAddress,
        BigDecimal locationLng,
        BigDecimal locationLat,
        String stallMark,
        LocalDateTime locationUpdateTime,
        String status,
        String statusReason,
        LocalDateTime auditPassTime,
        LocalDateTime openBusinessTime,
        Integer parallelCount,
        Integer bufferMinutes,
        Integer voiceEnabled,
        LocalTime quietStart,
        LocalTime quietEnd
) {
}
