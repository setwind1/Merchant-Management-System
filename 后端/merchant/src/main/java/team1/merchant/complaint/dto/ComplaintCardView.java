package team1.merchant.complaint.dto;

import java.time.LocalDateTime;

/**
 * 投诉卡片（3.8.3 我的投诉、5.6.7 列表）。
 */
public record ComplaintCardView(
        Long id,
        String complaintNo,
        Long merchantId,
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
