package team1.merchant.content.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端任务接收详情：任务信息 + 接收者信息 + 全部提交记录。
 */
public record TaskReceiverDetailView(
        Long taskId,
        String taskTitle,
        String taskRequirement,
        String taskMaterialType,
        LocalDateTime taskDeadline,
        String taskStatus,
        Long receiverId,
        Long merchantId,
        String shopName,
        String receiverStatus,
        int submitCount,
        LocalDateTime lastSubmitTime,
        boolean overdue,
        Long reviewerId,
        LocalDateTime reviewTime,
        List<TaskReceiverView.SubmissionView> submissions
) {
}
