package team1.merchant.inspection.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端整改详情：基础字段 + 全部提交记录。
 */
public record AdminRectificationDetail(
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
        List<RectificationView.SubmissionView> submissions
) {
}
