package team1.merchant.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.crypto.PhoneCryptor;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.common.util.JsonUtils;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.shop.dto.ApplicationAuditRequest;
import team1.merchant.shop.dto.ApplicationResponse;
import team1.merchant.shop.dto.ApplicationSubmitRequest;
import team1.merchant.shop.dto.PendingApplicationView;
import team1.merchant.shop.entity.ApplicationAuditItem;
import team1.merchant.shop.entity.MerchantApplication;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.entity.MerchantQualification;
import team1.merchant.shop.enums.ApplicationStatus;
import team1.merchant.shop.enums.AuditResult;
import team1.merchant.shop.enums.MerchantStatus;
import team1.merchant.shop.enums.QualificationType;
import team1.merchant.shop.mapper.ApplicationAuditItemMapper;
import team1.merchant.shop.mapper.MerchantApplicationMapper;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.mapper.MerchantQualificationMapper;
import team1.merchant.shop.service.ShopApplicationService;
import team1.merchant.shop.service.ShopProfileService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 入驻申请服务实现。
 *
 * <p>三条规则：</p>
 * <ol>
 *   <li>待审核时资料只读，驳回后才能重新提交，重提生成新版本；</li>
 *   <li>全部资料项通过才转“休息中”，任一项不通过即整体驳回（BR-30）；</li>
 *   <li>身份证号只加密存 {@code id_card_cipher}，快照里只放脱敏值。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopApplicationServiceImpl implements ShopApplicationService {

    private static final int MAX_OPINION_LENGTH = 1000;
    private static final int MAX_ITEM_OPINION_LENGTH = 500;
    private static final String ID_CARD_MASK = "******";

    private final MerchantProfileMapper merchantProfileMapper;
    private final MerchantApplicationMapper merchantApplicationMapper;
    private final ApplicationAuditItemMapper applicationAuditItemMapper;
    private final MerchantQualificationMapper merchantQualificationMapper;
    private final ShopProfileService shopProfileService;
    private final PhoneCryptor phoneCryptor;
    private final NotifyService notifyService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationResponse submit(Long accountId, ApplicationSubmitRequest request) {
        MerchantProfile profile = merchantProfileMapper.selectOne(new LambdaQueryWrapper<MerchantProfile>()
                .eq(MerchantProfile::getAccountId, accountId)
                .last("limit 1"));

        if (profile != null) {
            MerchantStatus status = MerchantStatus.of(profile.getStatus());
            if (status == MerchantStatus.WAIT_AUDIT) {
                throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "入驻资料已提交，请等待审核");
            }
            if (status != MerchantStatus.REJECTED) {
                throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "已入驻商家不能重复提交入驻资料");
            }
        } else {
            profile = new MerchantProfile();
            profile.setAccountId(accountId);
            profile.setParallelCount(1);
            profile.setBufferMinutes(3);
            profile.setVoiceEnabled(1);
        }

        fillProfile(profile, request);
        profile.setStatus(MerchantStatus.WAIT_AUDIT.name());
        profile.setStatusReason(null);
        profile.setStatusTime(LocalDateTime.now());
        if (profile.getId() == null) {
            merchantProfileMapper.insert(profile);
        } else {
            merchantProfileMapper.updateById(profile);
            // updateById 默认忽略 null 字段，驳回原因需要显式清空，避免“待审核”还挂着上次的驳回意见
            merchantProfileMapper.update(null, new LambdaUpdateWrapper<MerchantProfile>()
                    .eq(MerchantProfile::getId, profile.getId())
                    .set(MerchantProfile::getStatusReason, null));
        }

        MerchantApplication application = new MerchantApplication();
        application.setMerchantId(profile.getId());
        application.setSubmitVersion(nextVersion(profile.getId()));
        application.setSnapshot(buildSnapshot(request));
        application.setStatus(ApplicationStatus.WAIT_AUDIT.name());
        application.setSubmitTime(LocalDateTime.now());
        merchantApplicationMapper.insert(application);

        replaceQualifications(profile.getId(), request.qualifications());
        log.info("提交入驻资料 merchantId={} version={}", profile.getId(), application.getSubmitVersion());
        return buildResponse(profile, application, List.of());
    }

    @Override
    public ApplicationResponse current(Long accountId) {
        MerchantProfile profile = shopProfileService.requireByAccountId(accountId);
        MerchantApplication application = latestApplication(profile.getId());
        return buildResponse(profile, application, auditItems(application));
    }

    @Override
    public List<ApplicationResponse> history(Long accountId) {
        MerchantProfile profile = shopProfileService.requireByAccountId(accountId);
        List<MerchantApplication> applications = merchantApplicationMapper.selectList(
                new LambdaQueryWrapper<MerchantApplication>()
                        .eq(MerchantApplication::getMerchantId, profile.getId())
                        .orderByDesc(MerchantApplication::getSubmitVersion));
        List<ApplicationResponse> responses = new ArrayList<>(applications.size());
        for (MerchantApplication application : applications) {
            responses.add(buildResponse(profile, application, auditItems(application)));
        }
        return responses;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationResponse audit(Long adminId, Long applicationId, ApplicationAuditRequest request) {
        MerchantApplication application = merchantApplicationMapper.selectById(applicationId);
        if (application == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "入驻申请不存在");
        }
        if (!ApplicationStatus.WAIT_AUDIT.name().equals(application.getStatus())) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "该申请已审核，不能重复审核");
        }

        boolean allPass = true;
        int index = 0;
        for (ApplicationAuditRequest.AuditItem item : request.items()) {
            AuditResult result;
            try {
                result = AuditResult.valueOf(item.result().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BizException(ErrorCode.PARAM_INVALID, "审核结论只能是 PASS 或 REJECT");
            }
            if (result == AuditResult.REJECT) {
                allPass = false;
                if (!StringUtils.hasText(item.opinion())) {
                    throw new BizException(ErrorCode.PARAM_INVALID,
                            "不通过的资料项必须填写意见：" + item.itemName());
                }
            }
            ApplicationAuditItem auditItem = new ApplicationAuditItem();
            auditItem.setApplicationId(application.getId());
            auditItem.setMerchantId(application.getMerchantId());
            auditItem.setItemGroup(item.itemGroup());
            auditItem.setItemCode(item.itemCode());
            auditItem.setItemName(item.itemName());
            auditItem.setResult(result.name());
            auditItem.setOpinion(truncate(item.opinion(), MAX_ITEM_OPINION_LENGTH));
            auditItem.setSortNo(item.sortNo() == null ? index : item.sortNo());
            applicationAuditItemMapper.insert(auditItem);
            index++;
        }

        String opinion = allPass
                ? truncate(request.overallOpinion(), MAX_OPINION_LENGTH)
                : rejectOpinion(request);
        application.setStatus(allPass ? ApplicationStatus.APPROVED.name() : ApplicationStatus.REJECTED.name());
        application.setAuditTime(LocalDateTime.now());
        application.setAuditorId(adminId);
        application.setAuditOpinion(opinion);
        merchantApplicationMapper.updateById(application);

        if (allPass) {
            shopProfileService.markAuditPassed(application.getMerchantId());
        } else {
            shopProfileService.markAuditRejected(application.getMerchantId(), opinion);
        }
        log.info("入驻审核 applicationId={} result={} auditor={}", applicationId,
                allPass ? "APPROVED" : "REJECTED", adminId);

        MerchantProfile profile = shopProfileService.requireByMerchantId(application.getMerchantId());
        // 审核结果是商家必达消息（BR-39）：与审核结论同事务写入
        notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                NotifyConstants.MSG_AUDIT_RESULT, "入驻审核结果",
                allPass ? "入驻审核已通过，请确认位置并开始营业"
                        : "入驻资料被驳回：" + (opinion == null ? "" : opinion),
                NotifyConstants.BIZ_MERCHANT, application.getMerchantId());
        return buildResponse(profile, application, auditItems(application));
    }

    // ===================== 管理端 =====================

    @Override
    public PageResult<PendingApplicationView> pending(int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? 10 : Math.min(size, 100);
        Page<MerchantApplication> result = merchantApplicationMapper.selectPage(
                new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<MerchantApplication>()
                        .eq(MerchantApplication::getStatus, ApplicationStatus.WAIT_AUDIT.name())
                        .orderByAsc(MerchantApplication::getSubmitTime));
        List<Long> merchantIds = result.getRecords().stream()
                .map(MerchantApplication::getMerchantId).toList();
        Map<Long, MerchantProfile> profiles = new HashMap<>();
        if (!merchantIds.isEmpty()) {
            for (MerchantProfile profile : merchantProfileMapper.selectList(
                    new LambdaQueryWrapper<MerchantProfile>().in(MerchantProfile::getId, merchantIds))) {
                profiles.put(profile.getId(), profile);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        List<PendingApplicationView> views = result.getRecords().stream()
                .map(application -> {
                    MerchantProfile profile = profiles.get(application.getMerchantId());
                    long waitHours = application.getSubmitTime() == null ? 0
                            : Duration.between(application.getSubmitTime(), now).toHours();
                    return new PendingApplicationView(
                            application.getId(),
                            application.getMerchantId(),
                            profile == null ? null : profile.getShopName(),
                            profile == null ? null : profile.getOperatorName(),
                            application.getSubmitVersion(),
                            application.getSubmitTime(),
                            waitHours,
                            waitHours > 48);
                })
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public ApplicationResponse adminDetail(Long applicationId) {
        MerchantApplication application = merchantApplicationMapper.selectById(applicationId);
        if (application == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "入驻申请不存在");
        }
        MerchantProfile profile = shopProfileService.requireByMerchantId(application.getMerchantId());
        return buildResponse(profile, application, auditItems(application));
    }

    // ===================== 内部方法 =====================

    private void fillProfile(MerchantProfile profile, ApplicationSubmitRequest request) {
        profile.setShopName(request.shopName().trim());
        profile.setOperatorName(request.operatorName().trim());
        profile.setIdCardCipher(phoneCryptor.encrypt(request.idCard()));
        profile.setContactPhone(request.contactPhone());
        profile.setCategoryCode(request.categoryCode());
        profile.setAreaCode(request.areaCode());
        profile.setIntro(request.intro());
        if (request.lng() != null && request.lat() != null) {
            profile.setLocationLng(request.lng());
            profile.setLocationLat(request.lat());
            profile.setLocationUpdateTime(LocalDateTime.now());
        }
        profile.setLocationAddress(request.address());
        profile.setStallMark(request.stallMark());
    }

    private int nextVersion(Long merchantId) {
        MerchantApplication latest = merchantApplicationMapper.selectOne(
                new LambdaQueryWrapper<MerchantApplication>()
                        .eq(MerchantApplication::getMerchantId, merchantId)
                        .orderByDesc(MerchantApplication::getSubmitVersion)
                        .last("limit 1"));
        return latest == null ? 1 : latest.getSubmitVersion() + 1;
    }

    /**
     * 快照按资料组组织，身份证号只留脱敏值；每次提交都是一份独立版本（4.1.4）。
     */
    private String buildSnapshot(ApplicationSubmitRequest request) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        Map<String, Object> subject = new LinkedHashMap<>();
        subject.put("operatorName", request.operatorName());
        subject.put("idCard", ID_CARD_MASK);
        subject.put("contactPhone", request.contactPhone());
        snapshot.put("SUBJECT", subject);

        Map<String, Object> business = new LinkedHashMap<>();
        business.put("shopName", request.shopName());
        business.put("categoryCode", request.categoryCode());
        business.put("areaCode", request.areaCode());
        business.put("intro", request.intro());
        snapshot.put("BUSINESS", business);

        List<Map<String, Object>> qualifications = new ArrayList<>();
        if (request.qualifications() != null) {
            for (ApplicationSubmitRequest.QualificationItem item : request.qualifications()) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("qualType", item.qualType());
                entry.put("fileId", item.fileId());
                entry.put("certNo", item.certNo());
                entry.put("expireDate", item.expireDate());
                qualifications.add(entry);
            }
        }
        snapshot.put("QUALIFICATION", qualifications);

        Map<String, Object> location = new LinkedHashMap<>();
        location.put("address", request.address());
        location.put("lng", request.lng());
        location.put("lat", request.lat());
        location.put("stallMark", request.stallMark());
        snapshot.put("LOCATION", location);

        return JsonUtils.toJson(snapshot);
    }

    private void replaceQualifications(Long merchantId,
                                       List<ApplicationSubmitRequest.QualificationItem> items) {
        // 逻辑删除旧资质，再写入本次提交的材料（重新提交覆盖，历史留在申请快照里）
        merchantQualificationMapper.delete(new LambdaQueryWrapper<MerchantQualification>()
                .eq(MerchantQualification::getMerchantId, merchantId));
        if (items == null) {
            return;
        }
        for (ApplicationSubmitRequest.QualificationItem item : items) {
            MerchantQualification qualification = new MerchantQualification();
            qualification.setMerchantId(merchantId);
            qualification.setQualType(QualificationType.parse(item.qualType()).name());
            qualification.setFileId(item.fileId());
            qualification.setCertNo(item.certNo());
            qualification.setExpireDate(item.expireDate());
            qualification.setStatus("VALID");
            merchantQualificationMapper.insert(qualification);
        }
    }

    private MerchantApplication latestApplication(Long merchantId) {
        return merchantApplicationMapper.selectOne(new LambdaQueryWrapper<MerchantApplication>()
                .eq(MerchantApplication::getMerchantId, merchantId)
                .orderByDesc(MerchantApplication::getSubmitVersion)
                .last("limit 1"));
    }

    private List<ApplicationAuditItem> auditItems(MerchantApplication application) {
        if (application == null) {
            return List.of();
        }
        return applicationAuditItemMapper.selectList(new LambdaQueryWrapper<ApplicationAuditItem>()
                .eq(ApplicationAuditItem::getApplicationId, application.getId())
                .orderByAsc(ApplicationAuditItem::getSortNo));
    }

    private String rejectOpinion(ApplicationAuditRequest request) {
        if (StringUtils.hasText(request.overallOpinion())) {
            return truncate(request.overallOpinion(), MAX_OPINION_LENGTH);
        }
        String aggregated = request.items().stream()
                .filter(item -> AuditResult.REJECT.name().equalsIgnoreCase(item.result()))
                .map(item -> item.itemName() + "：" + (item.opinion() == null ? "" : item.opinion().trim()))
                .collect(Collectors.joining("；"));
        return truncate(aggregated, MAX_OPINION_LENGTH);
    }

    private ApplicationResponse buildResponse(MerchantProfile profile, MerchantApplication application,
                                              List<ApplicationAuditItem> items) {
        List<ApplicationResponse.AuditItemView> itemViews = items.stream()
                .map(item -> new ApplicationResponse.AuditItemView(
                        item.getItemGroup(), item.getItemCode(), item.getItemName(),
                        item.getResult(), item.getOpinion()))
                .toList();
        return new ApplicationResponse(
                profile.getId(),
                profile.getStatus(),
                application == null ? null : application.getId(),
                application == null ? null : application.getSubmitVersion(),
                application == null ? null : application.getStatus(),
                application == null ? null : application.getSubmitTime(),
                application == null ? null : application.getAuditTime(),
                application == null ? null : application.getAuditOpinion(),
                itemViews);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
