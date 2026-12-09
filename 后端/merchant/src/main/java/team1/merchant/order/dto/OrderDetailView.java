package team1.merchant.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情（3.6.2 状态时间轴、4.6.6 明细与操作日志）。
 */
public record OrderDetailView(
        Long orderId,
        String orderNo,
        Long merchantId,
        Long accountId,
        String pickupNo,
        String status,
        String orderType,
        BigDecimal totalAmount,
        Integer itemCount,
        String remark,
        LocalDateTime createTime,
        LocalDateTime acceptTime,
        LocalDateTime makeDoneTime,
        LocalDateTime pickupTime,
        LocalDateTime cancelTime,
        String cancelType,
        String cancelReason,
        String cancelApplyStatus,
        String cancelApplyReason,
        String cancelRefuseReason,
        List<ItemView> items,
        ShortageView shortage,
        List<LogView> operationLogs
) {

    public record ItemView(
            Long id,
            Long productId,
            String productName,
            BigDecimal basePrice,
            BigDecimal optionAmount,
            BigDecimal unitAmount,
            Integer quantity,
            BigDecimal itemAmount,
            Integer makeMinutes,
            String remark,
            String status,
            List<OptionView> options
    ) {
    }

    public record OptionView(
            Long id,
            String groupName,
            String optionName,
            BigDecimal addPrice,
            String status
    ) {
    }

    public record ShortageView(
            Long id,
            String status,
            String handleType,
            LocalDateTime expireTime,
            String userChoice,
            BigDecimal beforeAmount,
            BigDecimal afterAmount,
            List<ShortageItemView> items
    ) {
    }

    public record ShortageItemView(
            String groupName,
            String optionName,
            String handleType,
            String replaceOptionName,
            BigDecimal replaceAddPrice
    ) {
    }

    public record LogView(
            String action,
            String fromStatus,
            String toStatus,
            String operatorType,
            String remark,
            LocalDateTime createTime
    ) {
    }
}
