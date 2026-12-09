package team1.merchant.account.dto;

import java.time.LocalDateTime;

/**
 * 管理端用户视图（5.7.1 可见范围：手机号默认脱敏）。
 */
public record AdminUserView(
        Long accountId,
        String nickname,
        String avatar,
        String phone,
        String status,
        String statusReason,
        LocalDateTime registerTime,
        LocalDateTime lastLoginTime
) {
}
