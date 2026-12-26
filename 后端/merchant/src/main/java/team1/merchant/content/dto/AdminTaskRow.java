package team1.merchant.content.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端任务行（不含发布人姓名，发布人姓名由 admin 层聚合补全）。
 *
 * <p>统计口径：</p>
 * <ul>
 *   <li>{@code waitSubmitCount = pendingNotOverdueCount + pendingOverdueCount}（待提交包含已逾期）；</li>
 *   <li>{@code receiverCount = waitSubmitCount + submittedCount + approvedCount + rejectedCount}。</li>
 * </ul>
 */
public record AdminTaskRow(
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
        LocalDateTime createTime,
        long receiverCount,
        long waitSubmitCount,
        long pendingNotOverdueCount,
        long pendingOverdueCount,
        long submittedCount,
        long approvedCount,
        long rejectedCount
) {
}
