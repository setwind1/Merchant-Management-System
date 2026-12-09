package team1.merchant.content.dto;

import java.time.LocalDateTime;

/**
 * 任务接收情况（5.4.2：已提交、未提交、已驳回、已逾期）。
 */
public record TaskReceiverView(
        Long receiverId,
        Long merchantId,
        String status,
        int submitCount,
        LocalDateTime lastSubmitTime,
        boolean overdue,
        Long reviewerId,
        LocalDateTime reviewTime
) {
}
