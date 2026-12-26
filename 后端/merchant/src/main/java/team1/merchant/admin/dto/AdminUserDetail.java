package team1.merchant.admin.dto;

import java.time.LocalDateTime;

/**
 * 管理端用户详情：完整资料（手机号仍默认脱敏，查看明文走独立的敏感接口）。
 */
public record AdminUserDetail(
        Long accountId,
        String nickname,
        String avatar,
        String gender,
        String commonRemark,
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
