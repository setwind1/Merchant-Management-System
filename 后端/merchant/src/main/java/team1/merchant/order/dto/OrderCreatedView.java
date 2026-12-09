package team1.merchant.order.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 下单结果（3.4.4）。
 *
 * @param waitMinutes         当前预计等待分钟数（含缓冲 B）
 * @param estimatedPickupTime 预计取餐时间
 */
public record OrderCreatedView(
        Long orderId,
        String orderNo,
        String pickupNo,
        String status,
        LocalDate bizDate,
        BigDecimal totalAmount,
        Integer itemCount,
        Integer waitMinutes,
        LocalDateTime estimatedPickupTime
) {
}
