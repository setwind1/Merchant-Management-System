package team1.merchant.admin.dto;

import team1.merchant.complaint.dto.ComplaintDetailView;

/**
 * 管理端投诉详情：原有详情 + 商家名称 + 用户昵称 + 用户账号 ID。
 */
public record AdminComplaintDetailView(
        ComplaintDetailView detail,
        Long accountId,
        String userNickname,
        String shopName
) {
}
