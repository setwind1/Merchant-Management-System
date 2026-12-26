package team1.merchant.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.shop.dto.AdminMerchantDetailResponse;
import team1.merchant.shop.dto.ShopProfileResponse;
import team1.merchant.shop.dto.UpdateShopProfileRequest;
import team1.merchant.shop.entity.MerchantChangeLog;
import team1.merchant.shop.entity.MerchantLocationLog;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.entity.MerchantQualification;
import team1.merchant.shop.enums.MerchantStatus;
import team1.merchant.shop.mapper.MerchantChangeLogMapper;
import team1.merchant.shop.mapper.MerchantLocationLogMapper;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.mapper.MerchantQualificationMapper;
import team1.merchant.shop.service.BizDateService;
import team1.merchant.shop.service.ShopBusinessHoursService;
import team1.merchant.shop.service.ShopProfileService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 商家档案与状态机实现。
 *
 * <p>所有状态变更都带 {@code where status = 原状态} 的条件更新：并发下只有一个能成功，
 * 影响行数为 0 一律返回 30009（状态已变化，请刷新）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopProfileServiceImpl implements ShopProfileService {

    private static final int MAX_CHANGE_VALUE_LENGTH = 1000;

    private final MerchantProfileMapper merchantProfileMapper;
    private final MerchantChangeLogMapper merchantChangeLogMapper;
    private final ShopBusinessHoursService shopBusinessHoursService;
    private final BizDateService bizDateService;
    private final MerchantQualificationMapper merchantQualificationMapper;
    private final MerchantLocationLogMapper merchantLocationLogMapper;
    private final NotifyService notifyService;

    @Override
    public MerchantProfile getByAccountId(Long accountId) {
        if (accountId == null) {
            return null;
        }
        return merchantProfileMapper.selectOne(new LambdaQueryWrapper<MerchantProfile>()
                .eq(MerchantProfile::getAccountId, accountId)
                .last("limit 1"));
    }

    @Override
    public MerchantProfile requireByAccountId(Long accountId) {
        MerchantProfile profile = getByAccountId(accountId);
        if (profile == null) {
            throw new BizException(ErrorCode.MERCHANT_NOT_FOUND, "尚未创建商家档案");
        }
        return profile;
    }

    @Override
    public MerchantProfile requireByMerchantId(Long merchantId) {
        if (merchantId == null) {
            throw new BizException(ErrorCode.MERCHANT_NOT_FOUND);
        }
        MerchantProfile profile = merchantProfileMapper.selectById(merchantId);
        if (profile == null) {
            throw new BizException(ErrorCode.MERCHANT_NOT_FOUND);
        }
        return profile;
    }

    @Override
    public ShopProfileResponse getProfile(Long merchantId) {
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse updateProfile(Long merchantId, Long operatorAccountId,
                                             UpdateShopProfileRequest request) {
        MerchantProfile profile = requireByMerchantId(merchantId);
        MerchantStatus status = MerchantStatus.of(profile.getStatus());
        if (status == MerchantStatus.WAIT_AUDIT || status == MerchantStatus.REJECTED) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "入驻资料审核中，请通过审核后再修改");
        }
        if (status == MerchantStatus.DISABLED) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "商家已被停用，暂不可修改资料");
        }

        List<MerchantChangeLog> changeLogs = new ArrayList<>();
        if (request.shopName() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "shopName", "摊车名称",
                    profile.getShopName(), request.shopName()));
            profile.setShopName(request.shopName().trim());
        }
        if (request.avatar() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "avatar", "商家头像",
                    profile.getAvatar(), request.avatar()));
            profile.setAvatar(request.avatar().trim());
        }
        if (request.categoryCode() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "categoryCode", "主营品类",
                    profile.getCategoryCode(), request.categoryCode()));
            profile.setCategoryCode(request.categoryCode());
        }
        if (request.areaCode() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "areaCode", "经营区域",
                    profile.getAreaCode(), request.areaCode()));
            profile.setAreaCode(request.areaCode());
        }
        if (request.intro() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "intro", "商家简介",
                    profile.getIntro(), request.intro()));
            profile.setIntro(request.intro());
        }
        if (request.contactPhone() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "contactPhone", "联系电话",
                    profile.getContactPhone(), request.contactPhone()));
            profile.setContactPhone(request.contactPhone());
        }
        if (request.parallelCount() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "parallelCount", "同时制作数",
                    profile.getParallelCount(), request.parallelCount()));
            profile.setParallelCount(request.parallelCount());
        }
        if (request.bufferMinutes() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "bufferMinutes", "缓冲时间",
                    profile.getBufferMinutes(), request.bufferMinutes()));
            profile.setBufferMinutes(request.bufferMinutes());
        }
        if (request.voiceEnabled() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "voiceEnabled", "语音播报开关",
                    profile.getVoiceEnabled(), request.voiceEnabled()));
            profile.setVoiceEnabled(request.voiceEnabled());
        }
        if (request.quietStart() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "quietStart", "静音开始时间",
                    profile.getQuietStart(), request.quietStart()));
            profile.setQuietStart(request.quietStart());
        }
        if (request.quietEnd() != null) {
            changeLogs.add(buildChange(profile, operatorAccountId, "quietEnd", "静音结束时间",
                    profile.getQuietEnd(), request.quietEnd()));
            profile.setQuietEnd(request.quietEnd());
        }

        merchantProfileMapper.updateById(profile);
        changeLogs.forEach(merchantChangeLogMapper::insert);
        return toResponse(profile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse startBusiness(Long merchantId) {
        MerchantProfile profile = requireByMerchantId(merchantId);
        MerchantStatus status = MerchantStatus.of(profile.getStatus());
        if (status != MerchantStatus.RESTING) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "只有休息中可以开始营业");
        }
        if (profile.getLocationLng() == null || profile.getLocationLat() == null) {
            throw new BizException(ErrorCode.MERCHANT_LOCATION_REQUIRED);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, MerchantStatus.RESTING.name())
                .set(MerchantProfile::getStatus, MerchantStatus.OPEN.name())
                .set(MerchantProfile::getStatusTime, now)
                .set(MerchantProfile::getOpenBusinessTime, now));
        if (rows == 0) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_CHANGED);
        }
        log.info("商家开始营业 merchantId={}", merchantId);
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse stopBusiness(Long merchantId) {
        transition(merchantId, MerchantStatus.OPEN, MerchantStatus.RESTING);
        log.info("商家结束营业 merchantId={}", merchantId);
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse pauseBusiness(Long merchantId) {
        transition(merchantId, MerchantStatus.OPEN, MerchantStatus.PAUSED);
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse resumeBusiness(Long merchantId) {
        transition(merchantId, MerchantStatus.PAUSED, MerchantStatus.OPEN);
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse disableByAdmin(Long merchantId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.REASON_REQUIRED);
        }
        MerchantProfile profile = requireByMerchantId(merchantId);
        MerchantStatus status = MerchantStatus.of(profile.getStatus());
        if (!status.isStoppable()) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "当前状态不可停用");
        }
        int rows = merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, status.name())
                .set(MerchantProfile::getStatus, MerchantStatus.DISABLED.name())
                .set(MerchantProfile::getStatusReason, reason)
                .set(MerchantProfile::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_CHANGED);
        }
        log.info("商家被停用 merchantId={} reason={}", merchantId, reason);
        // 规格 5.3：停用需通知商家；与状态变更同事务写入站内消息
        notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                NotifyConstants.MSG_ACCOUNT_STATUS, "商家已被停用", "停用原因：" + reason,
                NotifyConstants.BIZ_MERCHANT, merchantId);
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopProfileResponse restoreByAdmin(Long merchantId) {
        MerchantProfile profile = requireByMerchantId(merchantId);
        if (MerchantStatus.of(profile.getStatus()) != MerchantStatus.DISABLED) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "只有被停用的商家可以恢复");
        }
        int rows = merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, MerchantStatus.DISABLED.name())
                .set(MerchantProfile::getStatus, MerchantStatus.RESTING.name())
                .set(MerchantProfile::getStatusReason, null)
                .set(MerchantProfile::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_CHANGED);
        }
        log.info("商家恢复 merchantId={}", merchantId);
        return toResponse(requireByMerchantId(merchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAuditPassed(Long merchantId) {
        LocalDateTime now = LocalDateTime.now();
        int rows = merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, MerchantStatus.WAIT_AUDIT.name())
                .set(MerchantProfile::getStatus, MerchantStatus.RESTING.name())
                .set(MerchantProfile::getStatusReason, null)
                .set(MerchantProfile::getStatusTime, now)
                .set(MerchantProfile::getAuditPassTime, now));
        if (rows == 0) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_CHANGED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAuditRejected(Long merchantId, String reason) {
        int rows = merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, MerchantStatus.WAIT_AUDIT.name())
                .set(MerchantProfile::getStatus, MerchantStatus.REJECTED.name())
                .set(MerchantProfile::getStatusReason, reason)
                .set(MerchantProfile::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_CHANGED);
        }
    }

    @Override
    public List<Long> listAllMerchantIds() {
        return merchantProfileMapper.selectList(new LambdaQueryWrapper<MerchantProfile>()
                        .select(MerchantProfile::getId))
                .stream().map(MerchantProfile::getId).toList();
    }

    @Override
    public List<Long> listMerchantIdsByCategory(String categoryCode) {
        return merchantProfileMapper.selectList(new LambdaQueryWrapper<MerchantProfile>()
                        .eq(StringUtils.hasText(categoryCode), MerchantProfile::getCategoryCode, categoryCode)
                        .select(MerchantProfile::getId))
                .stream().map(MerchantProfile::getId).toList();
    }

    @Override
    public team1.merchant.common.api.PageResult<ShopProfileResponse> adminList(String keyword, String status,
                                                                              int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? 10 : Math.min(size, 100);
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<MerchantProfile> result =
                merchantProfileMapper.selectPage(
                        new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                        new LambdaQueryWrapper<MerchantProfile>()
                                .like(StringUtils.hasText(keyword), MerchantProfile::getShopName, keyword)
                                .eq(StringUtils.hasText(status), MerchantProfile::getStatus, status)
                                .orderByDesc(MerchantProfile::getCreateTime));
        List<ShopProfileResponse> list = result.getRecords().stream().map(this::toResponse).toList();
        return team1.merchant.common.api.PageResult.of(list, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public java.util.Map<Long, String> shopNames(java.util.Collection<Long> merchantIds) {
        java.util.Map<Long, String> names = new java.util.HashMap<>();
        if (merchantIds == null || merchantIds.isEmpty()) {
            return names;
        }
        java.util.List<Long> ids = merchantIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return names;
        }
        for (MerchantProfile profile : merchantProfileMapper.selectList(new LambdaQueryWrapper<MerchantProfile>()
                .in(MerchantProfile::getId, ids)
                .select(MerchantProfile::getId, MerchantProfile::getShopName))) {
            names.put(profile.getId(), profile.getShopName());
        }
        return names;
    }

    @Override
    public AdminMerchantDetailResponse adminDetail(Long merchantId) {
        MerchantProfile profile = requireByMerchantId(merchantId);
        List<MerchantQualification> qualifications = merchantQualificationMapper.selectList(
                new LambdaQueryWrapper<MerchantQualification>()
                        .eq(MerchantQualification::getMerchantId, merchantId)
                        .orderByAsc(MerchantQualification::getQualType));
        List<MerchantChangeLog> changeLogs = merchantChangeLogMapper.selectList(
                new LambdaQueryWrapper<MerchantChangeLog>()
                        .eq(MerchantChangeLog::getMerchantId, merchantId)
                        .orderByDesc(MerchantChangeLog::getChangeTime));
        List<MerchantLocationLog> locationLogs = merchantLocationLogMapper.selectList(
                new LambdaQueryWrapper<MerchantLocationLog>()
                        .eq(MerchantLocationLog::getMerchantId, merchantId)
                        .orderByDesc(MerchantLocationLog::getChangeTime));
        // 审核历史由 admin 层聚合补入；此处先返回空数组，避免 shop 反向依赖 admin 或另一服务调用环路
        return new AdminMerchantDetailResponse(toResponse(profile), qualifications, List.of(),
                changeLogs, locationLogs);
    }

    @Override
    public java.util.Map<Long, team1.merchant.shop.dto.MerchantBrief> merchantBriefsByAccountIds(
            java.util.Collection<Long> accountIds) {
        java.util.Map<Long, team1.merchant.shop.dto.MerchantBrief> briefs = new java.util.HashMap<>();
        if (accountIds == null || accountIds.isEmpty()) {
            return briefs;
        }
        java.util.List<Long> ids = accountIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return briefs;
        }
        for (MerchantProfile profile : merchantProfileMapper.selectList(new LambdaQueryWrapper<MerchantProfile>()
                .in(MerchantProfile::getAccountId, ids)
                .select(MerchantProfile::getId, MerchantProfile::getAccountId,
                        MerchantProfile::getShopName, MerchantProfile::getStatus))) {
            briefs.put(profile.getAccountId(), new team1.merchant.shop.dto.MerchantBrief(
                    profile.getId(), profile.getShopName(), profile.getStatus()));
        }
        return briefs;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoSwitchStatus() {
        LocalDateTime now = LocalDateTime.now();
        List<MerchantProfile> candidates = merchantProfileMapper.selectList(
                new LambdaQueryWrapper<MerchantProfile>()
                        .in(MerchantProfile::getStatus,
                                MerchantStatus.RESTING.name(), MerchantStatus.OPEN.name()));
        int changed = 0;
        for (MerchantProfile profile : candidates) {
            boolean within = shopBusinessHoursService.isWithinBusinessHours(profile.getId(), now);
            MerchantStatus status = MerchantStatus.of(profile.getStatus());
            if (within && status == MerchantStatus.RESTING && hasOpenedToday(profile)) {
                changed += switchBySchedule(profile.getId(), MerchantStatus.RESTING,
                        MerchantStatus.OPEN, now, null);
            } else if (!within && status == MerchantStatus.OPEN) {
                changed += switchBySchedule(profile.getId(), MerchantStatus.OPEN,
                        MerchantStatus.RESTING, now, "营业时段结束");
            }
        }
        return changed;
    }

    private boolean hasOpenedToday(MerchantProfile profile) {
        return profile.getOpenBusinessTime() != null
                && bizDateService.currentBizDate(profile).equals(profile.getOpenBusinessTime().toLocalDate());
    }

    private int switchBySchedule(Long merchantId, MerchantStatus from, MerchantStatus to,
                                 LocalDateTime now, String reason) {
        return merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, from.name())
                .set(MerchantProfile::getStatus, to.name())
                .set(MerchantProfile::getStatusTime, now)
                .set(MerchantProfile::getStatusReason, reason));
    }

    // ===================== 内部方法 =====================

    /**
     * 条件更新状态：from → to，影响行数为 0 视为并发冲突。
     */
    private void transition(Long merchantId, MerchantStatus from, MerchantStatus to) {
        from.checkTransitionTo(to);
        int rows = merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                .eq(MerchantProfile::getId, merchantId)
                .eq(MerchantProfile::getStatus, from.name())
                .set(MerchantProfile::getStatus, to.name())
                .set(MerchantProfile::getStatusTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_CHANGED);
        }
    }

    private MerchantChangeLog buildChange(MerchantProfile profile, Long operatorAccountId, String field,
                                          String label, Object oldValue, Object newValue) {
        MerchantChangeLog change = new MerchantChangeLog();
        change.setMerchantId(profile.getId());
        change.setChangeField(field);
        change.setFieldLabel(label);
        change.setOldValue(truncate(stringify(oldValue)));
        change.setNewValue(truncate(stringify(newValue)));
        change.setOperatorAccountId(operatorAccountId);
        change.setOperatorRole("MERCHANT");
        change.setChangeTime(LocalDateTime.now());
        return change;
    }

    private String stringify(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= MAX_CHANGE_VALUE_LENGTH ? value : value.substring(0, MAX_CHANGE_VALUE_LENGTH);
    }

    private ShopProfileResponse toResponse(MerchantProfile profile) {
        return new ShopProfileResponse(
                profile.getId(),
                profile.getShopName(),
                profile.getAvatar(),
                profile.getCategoryCode(),
                profile.getAreaCode(),
                profile.getIntro(),
                profile.getOperatorName(),
                profile.getContactPhone(),
                profile.getLocationAddress(),
                profile.getLocationLng(),
                profile.getLocationLat(),
                profile.getStallMark(),
                profile.getLocationUpdateTime(),
                profile.getStatus(),
                profile.getStatusReason(),
                profile.getAuditPassTime(),
                profile.getOpenBusinessTime(),
                profile.getParallelCount(),
                profile.getBufferMinutes(),
                profile.getVoiceEnabled(),
                profile.getQuietStart(),
                profile.getQuietEnd());
    }
}
