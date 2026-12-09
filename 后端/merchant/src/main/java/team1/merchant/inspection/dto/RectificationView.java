package team1.merchant.inspection.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 整改任务视图（含逐次提交与复核意见）。
 */
public record RectificationView(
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
        List<SubmissionView> submissions
) {

    public record SubmissionView(
            int submitNo,
            String content,
            List<String> fileIds,
            LocalDateTime submitTime,
            String reviewResult,
            String reviewOpinion,
            LocalDateTime reviewTime
    ) {
    }
}
