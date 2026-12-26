package team1.merchant.admin.dto;

import team1.merchant.content.dto.AdminTaskRow;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端任务视图：业务行 + 发布人姓名（admin 层聚合）。
 */
public record AdminTaskView(
        Long id,
        String title,
        String requirement,
        String materialType,
        String scopeType,
        List<String> scopeValue,
        LocalDateTime deadline,
        String status,
        LocalDateTime publishTime,
        Long publisherId,
        String publisherName,
        LocalDateTime createTime,
        long receiverCount,
        long waitSubmitCount,
        long pendingNotOverdueCount,
        long pendingOverdueCount,
        long submittedCount,
        long approvedCount,
        long rejectedCount
) {

    public static AdminTaskView of(AdminTaskRow row, String publisherName) {
        return new AdminTaskView(row.id(), row.title(), row.requirement(), row.materialType(),
                row.scopeType(), row.scopeValue(), row.deadline(), row.status(), row.publishTime(),
                row.publisherId(), publisherName, row.createTime(), row.receiverCount(),
                row.waitSubmitCount(), row.pendingNotOverdueCount(), row.pendingOverdueCount(),
                row.submittedCount(), row.approvedCount(), row.rejectedCount());
    }
}
