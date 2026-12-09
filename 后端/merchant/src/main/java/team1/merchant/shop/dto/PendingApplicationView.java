package team1.merchant.shop.dto;

import java.time.LocalDateTime;

/**
 * 管理端待审核商家（5.2.1：按提交时间升序，等待超过 48 小时标红）。
 */
public record PendingApplicationView(
        Long applicationId,
        Long merchantId,
        String shopName,
        String operatorName,
        Integer submitVersion,
        LocalDateTime submitTime,
        long waitHours,
        boolean overdue
) {
}
