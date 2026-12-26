package team1.merchant.inspection.dto;

import java.time.LocalDateTime;

/**
 * 管理端整改列表行：只包含基础字段与最近一次提交，避免列表塞入全部提交记录。
 */
public record AdminRectificationSummary(
        Long id,
        Long merchantId,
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
}
