package team1.merchant.admin.dto;

import java.time.LocalDateTime;

/**
 * 管理端用户行：账号信息（手机号默认脱敏）+ 订单数、投诉数 + 关联商家信息。
 */
public record AdminUserRow(
        Long accountId,
        String nickname,
        String avatar,
        String phone,
        String status,
        String statusReason,
        LocalDateTime registerTime,
        LocalDateTime lastLoginTime,
        long orderCount,
        long complaintCount,
        Long merchantId,
        String shopName,
        String merchantStatus
) {
}
