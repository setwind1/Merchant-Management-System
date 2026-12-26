package team1.merchant.admin.dto;

import team1.merchant.complaint.dto.AdminComplaintRow;

import java.time.LocalDateTime;

/**
 * 管理端投诉列表行：业务行 + 商家名称 + 用户昵称（名称由 admin 层批量聚合）。
 */
public record AdminComplaintView(
        Long id,
        String complaintNo,
        Long merchantId,
        String shopName,
        Long accountId,
        String userNickname,
        String type,
        String status,
        String summary,
        LocalDateTime createTime,
        LocalDateTime acceptDeadline,
        LocalDateTime handleDeadline,
        boolean acceptOverdue,
        boolean handleOverdue
) {

    public static AdminComplaintView of(AdminComplaintRow row, String shopName, String userNickname) {
        return new AdminComplaintView(row.id(), row.complaintNo(), row.merchantId(), shopName,
                row.accountId(), userNickname, row.type(), row.status(), row.summary(),
                row.createTime(), row.acceptDeadline(), row.handleDeadline(),
                row.acceptOverdue(), row.handleOverdue());
    }
}
