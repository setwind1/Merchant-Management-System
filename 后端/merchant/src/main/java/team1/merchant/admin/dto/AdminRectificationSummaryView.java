package team1.merchant.admin.dto;

import team1.merchant.inspection.dto.AdminRectificationSummary;
import team1.merchant.inspection.dto.RectificationView;

import java.time.LocalDateTime;

/**
 * 管理端整改列表视图：业务行 + 商家名称 + 最近一次提交。
 */
public record AdminRectificationSummaryView(
        Long id,
        Long merchantId,
        String shopName,
        String sourceType,
        Long sourceId,
        String problemDesc,
        String requirement,
        LocalDateTime deadline,
        String status,
        int submitCount,
        int rejectCount,
        LocalDateTime lastSubmitTime,
        RectificationView.SubmissionView latestSubmission
) {

    public static AdminRectificationSummaryView of(AdminRectificationSummary row, String shopName) {
        return new AdminRectificationSummaryView(row.id(), row.merchantId(), shopName, row.sourceType(),
                row.sourceId(), row.problemDesc(), row.requirement(), row.deadline(), row.status(),
                row.submitCount(), row.rejectCount(), row.lastSubmitTime(), row.latestSubmission());
    }
}
