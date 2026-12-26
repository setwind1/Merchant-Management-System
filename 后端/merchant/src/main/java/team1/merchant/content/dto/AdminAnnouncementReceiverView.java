package team1.merchant.content.dto;

import java.time.LocalDateTime;

/**
 * 管理端公告接收明细（已读/未读名单）。
 */
public record AdminAnnouncementReceiverView(
        Long merchantId,
        String shopName,
        LocalDateTime readTime,
        boolean read
) {
}
