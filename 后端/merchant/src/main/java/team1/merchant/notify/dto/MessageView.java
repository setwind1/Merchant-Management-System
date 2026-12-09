package team1.merchant.notify.dto;

import java.time.LocalDateTime;

/**
 * 站内消息视图（3.9）。
 */
public record MessageView(
        Long id,
        String msgType,
        String title,
        String content,
        String bizType,
        Long bizId,
        boolean read,
        LocalDateTime readTime,
        LocalDateTime createTime
) {
}
