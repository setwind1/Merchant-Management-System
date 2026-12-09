package team1.merchant.complaint.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 投诉详情（3.8.3 进度时间轴、5.6 处理详情）。
 */
public record ComplaintDetailView(
        Long id,
        String complaintNo,
        Long merchantId,
        Long orderId,
        String source,
        String type,
        String content,
        List<String> images,
        String contactPhone,
        String status,
        LocalDateTime acceptDeadline,
        LocalDateTime handleDeadline,
        LocalDateTime acceptTime,
        String responsibility,
        String measure,
        String handleOpinion,
        LocalDateTime handleTime,
        boolean upgraded,
        int reopenCount,
        int appealCount,
        LocalDateTime appealDeadline,
        LocalDateTime userConfirmTime,
        LocalDateTime closeTime,
        String closeType,
        LocalDateTime createTime,
        List<ProcessView> processes
) {

    public record ProcessView(
            String action,
            String operatorType,
            String content,
            String fromStatus,
            String toStatus,
            LocalDateTime createTime
    ) {
    }
}
