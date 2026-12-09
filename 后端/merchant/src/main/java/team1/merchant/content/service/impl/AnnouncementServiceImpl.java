package team1.merchant.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.common.util.JsonUtils;
import team1.merchant.content.dto.AnnouncementCardView;
import team1.merchant.content.dto.AnnouncementDetailView;
import team1.merchant.content.dto.AnnouncementPublishRequest;
import team1.merchant.content.entity.Announcement;
import team1.merchant.content.entity.AnnouncementReceiver;
import team1.merchant.content.enums.ContentConstants;
import team1.merchant.content.mapper.AnnouncementMapper;
import team1.merchant.content.mapper.AnnouncementReceiverMapper;
import team1.merchant.content.service.AnnouncementService;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.service.ShopProfileService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 公告服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnnouncementServiceImpl implements AnnouncementService {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final AnnouncementMapper announcementMapper;
    private final AnnouncementReceiverMapper announcementReceiverMapper;
    private final ShopProfileService shopProfileService;
    private final NotifyService notifyService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publish(Long publisherId, AnnouncementPublishRequest request) {
        List<Long> merchantIds = resolveScope(request.scopeType(), request.scopeValue());

        LocalDateTime now = LocalDateTime.now();
        boolean scheduled = ContentConstants.PUBLISH_SCHEDULED.equalsIgnoreCase(request.publishType())
                && request.publishTime() != null && request.publishTime().isAfter(now);

        Announcement announcement = new Announcement();
        announcement.setTitle(request.title().trim());
        announcement.setContent(request.content());
        announcement.setScopeType(request.scopeType().trim().toUpperCase());
        announcement.setScopeValue(request.scopeValue() == null || request.scopeValue().isEmpty()
                ? null : JsonUtils.toJson(request.scopeValue()));
        announcement.setNeedReceipt(Boolean.FALSE.equals(request.needReceipt()) ? 0 : 1);
        announcement.setPublishType(scheduled ? ContentConstants.PUBLISH_SCHEDULED : ContentConstants.PUBLISH_NOW);
        announcement.setPublishTime(scheduled ? request.publishTime() : now);
        announcement.setExpireTime(request.expireTime());
        announcement.setStatus(scheduled ? ContentConstants.ANN_SCHEDULED : ContentConstants.ANN_PUBLISHED);
        announcement.setPublisherId(publisherId);
        announcementMapper.insert(announcement);

        if (!scheduled) {
            expandReceivers(announcement, merchantIds);
        }
        log.info("公告{} announcementId={} 商家数={}",
                scheduled ? "定时发布" : "发布", announcement.getId(), merchantIds.size());
        return announcement.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long publisherId, Long announcementId) {
        int rows = announcementMapper.update(null, new LambdaUpdateWrapper<Announcement>()
                .eq(Announcement::getId, announcementId)
                .eq(Announcement::getStatus, ContentConstants.ANN_PUBLISHED)
                .set(Announcement::getStatus, ContentConstants.ANN_WITHDRAWN)
                .set(Announcement::getWithdrawTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "公告不存在或已撤回");
        }
    }

    @Override
    public PageResult<AnnouncementCardView> merchantList(Long merchantId, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<AnnouncementReceiver> receiverPage = announcementReceiverMapper.selectPage(
                new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<AnnouncementReceiver>()
                        .eq(AnnouncementReceiver::getMerchantId, merchantId)
                        .orderByDesc(AnnouncementReceiver::getCreateTime));
        List<AnnouncementReceiver> receivers = receiverPage.getRecords();
        if (receivers.isEmpty()) {
            return PageResult.empty(pageNo, pageSize);
        }
        List<Long> ids = receivers.stream().map(AnnouncementReceiver::getAnnouncementId).toList();
        Map<Long, Announcement> announcementMap = new LinkedHashMap<>();
        for (Announcement announcement : announcementMapper.selectList(
                new LambdaQueryWrapper<Announcement>()
                        .in(Announcement::getId, ids)
                        .eq(Announcement::getStatus, ContentConstants.ANN_PUBLISHED))) {
            announcementMap.put(announcement.getId(), announcement);
        }
        LocalDateTime now = LocalDateTime.now();
        List<AnnouncementCardView> cards = new ArrayList<>();
        for (AnnouncementReceiver receiver : receivers) {
            Announcement announcement = announcementMap.get(receiver.getAnnouncementId());
            if (announcement == null) {
                continue;
            }
            cards.add(new AnnouncementCardView(
                    announcement.getId(),
                    announcement.getTitle(),
                    announcement.getPublishTime(),
                    receiver.getReadTime() != null,
                    announcement.getExpireTime(),
                    announcement.getExpireTime() != null && announcement.getExpireTime().isBefore(now)));
        }
        return PageResult.of(cards, receiverPage.getTotal(), pageNo, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnnouncementDetailView merchantDetail(Long merchantId, Long announcementId) {
        AnnouncementReceiver receiver = announcementReceiverMapper.selectOne(
                new LambdaQueryWrapper<AnnouncementReceiver>()
                        .eq(AnnouncementReceiver::getAnnouncementId, announcementId)
                        .eq(AnnouncementReceiver::getMerchantId, merchantId)
                        .last("limit 1"));
        if (receiver == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "公告不存在");
        }
        Announcement announcement = announcementMapper.selectById(announcementId);
        if (announcement == null || !ContentConstants.ANN_PUBLISHED.equals(announcement.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "公告不存在或已撤回");
        }
        if (Integer.valueOf(1).equals(announcement.getNeedReceipt()) && receiver.getReadTime() == null) {
            LocalDateTime now = LocalDateTime.now();
            announcementReceiverMapper.update(null, new LambdaUpdateWrapper<AnnouncementReceiver>()
                    .eq(AnnouncementReceiver::getId, receiver.getId())
                    .isNull(AnnouncementReceiver::getReadTime)
                    .set(AnnouncementReceiver::getReadTime, now));
            receiver.setReadTime(now);
        }
        return new AnnouncementDetailView(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getContent(),
                announcement.getPublishTime(),
                Integer.valueOf(1).equals(announcement.getNeedReceipt()),
                receiver.getReadTime(),
                announcement.getExpireTime());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int publishScheduled() {
        List<Announcement> due = announcementMapper.selectList(new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getStatus, ContentConstants.ANN_SCHEDULED)
                .le(Announcement::getPublishTime, LocalDateTime.now())
                .last("limit 50"));
        int published = 0;
        for (Announcement announcement : due) {
            int rows = announcementMapper.update(null, new LambdaUpdateWrapper<Announcement>()
                    .eq(Announcement::getId, announcement.getId())
                    .eq(Announcement::getStatus, ContentConstants.ANN_SCHEDULED)
                    .set(Announcement::getStatus, ContentConstants.ANN_PUBLISHED));
            if (rows == 0) {
                continue;
            }
            List<Long> merchantIds = resolveScope(announcement.getScopeType(),
                    parseScopeValue(announcement.getScopeValue()));
            expandReceivers(announcement, merchantIds);
            published++;
        }
        return published;
    }

    // ===================== 内部方法 =====================

    private void expandReceivers(Announcement announcement, List<Long> merchantIds) {
        for (Long merchantId : merchantIds) {
            AnnouncementReceiver receiver = new AnnouncementReceiver();
            receiver.setAnnouncementId(announcement.getId());
            receiver.setMerchantId(merchantId);
            announcementReceiverMapper.insert(receiver);
        }
        for (Long merchantId : merchantIds) {
            MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
            notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                    NotifyConstants.MSG_ANNOUNCEMENT, "新公告：" + announcement.getTitle(),
                    "请查看公告详情", NotifyConstants.BIZ_ANNOUNCEMENT, announcement.getId());
        }
    }

    private List<Long> resolveScope(String scopeType, List<String> scopeValue) {
        if (!StringUtils.hasText(scopeType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "接收范围不能为空");
        }
        String type = scopeType.trim().toUpperCase();
        return switch (type) {
            case ContentConstants.SCOPE_ALL -> shopProfileService.listAllMerchantIds();
            case ContentConstants.SCOPE_MERCHANT -> parseMerchantIds(scopeValue);
            case ContentConstants.SCOPE_CATEGORY -> {
                if (scopeValue == null || scopeValue.isEmpty()) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "请选择品类");
                }
                LinkedHashSet<Long> ids = new LinkedHashSet<>();
                for (String code : scopeValue) {
                    ids.addAll(shopProfileService.listMerchantIdsByCategory(code));
                }
                yield new ArrayList<>(ids);
            }
            default -> throw new BizException(ErrorCode.PARAM_INVALID, "接收范围只能是 ALL / MERCHANT / CATEGORY");
        };
    }

    private List<Long> parseMerchantIds(List<String> scopeValue) {
        if (scopeValue == null || scopeValue.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择商家");
        }
        List<Long> ids = new ArrayList<>();
        for (String value : scopeValue) {
            try {
                ids.add(Long.valueOf(value));
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.PARAM_INVALID, "商家 ID 不合法: " + value);
            }
        }
        return ids;
    }

    private List<String> parseScopeValue(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return JsonUtils.mapper().readValue(json,
                    new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {
                    });
        } catch (Exception e) {
            return List.of();
        }
    }
}
