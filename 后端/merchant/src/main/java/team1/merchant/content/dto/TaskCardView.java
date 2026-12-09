package team1.merchant.content.dto;

import java.time.LocalDateTime;

/**
 * 任务卡片（4.8.2：标题、要求、截止时间、状态、是否逾期）。
 */
public record TaskCardView(
        Long id,
        String title,
        String requirement,
        LocalDateTime deadline,
        String status,
        boolean overdue
) {
}
