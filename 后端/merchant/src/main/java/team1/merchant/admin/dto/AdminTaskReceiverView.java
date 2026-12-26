package team1.merchant.admin.dto;

import team1.merchant.content.dto.TaskReceiverView;

import java.time.LocalDateTime;

/**
 * 管理端任务接收情况：接收记录 + 商家摊位名称（admin 层聚合）。
 */
public record AdminTaskReceiverView(
        Long receiverId,
        Long merchantId,
        String shopName,
        String status,
        int submitCount,
        LocalDateTime lastSubmitTime,
        boolean overdue,
        Long reviewerId,
        LocalDateTime reviewTime,
        TaskReceiverView.SubmissionView latestSubmission
) {

    public static AdminTaskReceiverView of(TaskReceiverView view, String shopName) {
        return new AdminTaskReceiverView(view.receiverId(), view.merchantId(), shopName, view.status(),
                view.submitCount(), view.lastSubmitTime(), view.overdue(), view.reviewerId(),
                view.reviewTime(), view.latestSubmission());
    }
}
