package team1.merchant.admin.dto;

import team1.merchant.content.dto.AdminAnnouncementRow;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端公告视图：业务行 + 发布人姓名（admin 层聚合）。
 */
public record AdminAnnouncementView(
        Long id,
        String title,
        String content,
        String scopeType,
        List<String> scopeValue,
        boolean needReceipt,
        String publishType,
        LocalDateTime publishTime,
        LocalDateTime expireTime,
        String status,
        Long publisherId,
        String publisherName,
        LocalDateTime withdrawTime,
        LocalDateTime createTime,
        long receiverCount,
        Long readCount,
        Long unreadCount
) {

    public static AdminAnnouncementView of(AdminAnnouncementRow row, String publisherName) {
        return new AdminAnnouncementView(row.id(), row.title(), row.content(), row.scopeType(),
                row.scopeValue(), row.needReceipt(), row.publishType(), row.publishTime(),
                row.expireTime(), row.status(), row.publisherId(), publisherName,
                row.withdrawTime(), row.createTime(), row.receiverCount(),
                row.readCount(), row.unreadCount());
    }
}
