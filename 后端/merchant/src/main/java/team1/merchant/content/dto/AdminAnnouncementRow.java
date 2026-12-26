package team1.merchant.content.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端公告行（不含发布人姓名，发布人姓名由 admin 层聚合补全）。
 *
 * @param scopeValue   解析后的范围值数组；ALL 范围为 null 时返回空数组
 * @param readCount    已读数；needReceipt=0 时为 null（无回执业务）
 * @param unreadCount  未读数；needReceipt=0 时为 null
 */
public record AdminAnnouncementRow(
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
        LocalDateTime withdrawTime,
        LocalDateTime createTime,
        long receiverCount,
        Long readCount,
        Long unreadCount
) {
}
