package team1.merchant.content.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.content.dto.AdminAnnouncementReceiverView;
import team1.merchant.content.dto.AdminAnnouncementRow;
import team1.merchant.content.dto.AnnouncementCardView;
import team1.merchant.content.dto.AnnouncementDetailView;
import team1.merchant.content.dto.AnnouncementPublishRequest;

/**
 * 公告服务（4.8.1、5.4.1）。
 *
 * <p>接收范围在发布时一次性展开为 {@code announcement_receiver}，而不是查询时动态匹配，
 * 否则“未读名单”每次都要反推，商家后入驻还会漏算。</p>
 */
public interface AnnouncementService {

    /**
     * 发布公告：立即发布或定时发布；立即发布时展开接收明细并逐商家发站内消息。
     */
    Long publish(Long publisherId, AnnouncementPublishRequest request);

    /**
     * 撤回未过期公告。
     */
    void withdraw(Long publisherId, Long announcementId);

    PageResult<AnnouncementCardView> merchantList(Long merchantId, int page, int size);

    /**
     * 商家查看详情，需要回执时上报已读。
     */
    AnnouncementDetailView merchantDetail(Long merchantId, Long announcementId);

    /**
     * 定时发布扫描，返回发布条数（每分钟）。
     */
    int publishScheduled();

    // ===================== 管理端 =====================

    /**
     * 管理端公告列表：按状态、标题关键词筛选。
     */
    PageResult<AdminAnnouncementRow> adminList(String status, String keyword, int page, int size);

    /**
     * 管理端公告详情（含正文）。
     */
    AdminAnnouncementRow adminDetail(Long announcementId);

    /**
     * 管理端公告接收明细（已读/未读名单），read 为空表示全部。
     */
    PageResult<AdminAnnouncementReceiverView> adminReceivers(Long announcementId, Boolean read,
                                                              int page, int size);
}
