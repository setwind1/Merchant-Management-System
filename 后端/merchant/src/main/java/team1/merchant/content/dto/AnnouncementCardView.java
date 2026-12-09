package team1.merchant.content.dto;

import java.time.LocalDateTime;

/**
 * 公告卡片（4.8.1 列表：标题、发布时间、已读状态）。
 */
public record AnnouncementCardView(
        Long id,
        String title,
        LocalDateTime publishTime,
        boolean read,
        LocalDateTime expireTime,
        boolean expired
) {
}
