package team1.merchant.complaint.dto;

import java.time.LocalDateTime;

/**
 * 管理端投诉列表行：在卡片字段基础上带 accountId，便于 admin 层聚合用户昵称。
 */
public record AdminComplaintRow(
        Long id,
        String complaintNo,
        Long merchantId,
        Long accountId,
        String type,
        String status,
        String summary,
        LocalDateTime createTime,
        LocalDateTime acceptDeadline,
        LocalDateTime handleDeadline,
        boolean acceptOverdue,
        boolean handleOverdue
) {
}
