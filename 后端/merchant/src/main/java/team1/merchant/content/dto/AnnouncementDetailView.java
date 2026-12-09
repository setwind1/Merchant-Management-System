package team1.merchant.content.dto;

import java.time.LocalDateTime;

/**
 * 公告详情（4.8.1：富文本正文，进入即上报已读）。
 */
public record AnnouncementDetailView(
        Long id,
        String title,
        String content,
        LocalDateTime publishTime,
        boolean needReceipt,
        LocalDateTime readTime,
        LocalDateTime expireTime
) {
}
