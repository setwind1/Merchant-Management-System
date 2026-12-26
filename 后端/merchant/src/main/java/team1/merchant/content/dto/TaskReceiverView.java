package team1.merchant.content.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务接收情况（5.4.2：已提交、未提交、已驳回、已逾期）。
 *
 * <p>管理端专用视图：追加最近一次提交摘要用于审核；商家端不使用本 DTO。</p>
 */
public record TaskReceiverView(
        Long receiverId,
        Long merchantId,
        String shopName,
        String status,
        int submitCount,
        LocalDateTime lastSubmitTime,
        boolean overdue,
        Long reviewerId,
        LocalDateTime reviewTime,
        SubmissionView latestSubmission
) {

    /**
     * 提交记录摘要（fileIds 已从 JSON 解析为数组）。
     */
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
