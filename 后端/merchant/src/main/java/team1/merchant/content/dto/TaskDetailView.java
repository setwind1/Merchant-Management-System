package team1.merchant.content.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务详情（4.8.2：要求、截止时间、提交记录与审核意见）。
 */
public record TaskDetailView(
        Long id,
        String title,
        String requirement,
        String materialType,
        LocalDateTime deadline,
        String status,
        boolean overdue,
        int submitCount,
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
