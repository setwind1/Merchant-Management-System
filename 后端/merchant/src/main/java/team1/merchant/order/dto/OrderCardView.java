package team1.merchant.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单卡片（3.6.1 用户端列表、4.6.6 商家端列表）。
 *
 * @param sameUserCount 同人多单标记：同一用户在该商家进行中的订单数（>1 时前端显示“同人 N 单”，BR-41）
 */
public record OrderCardView(
        Long orderId,
        String orderNo,
        Long merchantId,
        String pickupNo,
        String status,
        String orderType,
        BigDecimal totalAmount,
        Integer itemCount,
        String itemSummary,
        LocalDateTime createTime,
        Integer sameUserCount
) {
}
