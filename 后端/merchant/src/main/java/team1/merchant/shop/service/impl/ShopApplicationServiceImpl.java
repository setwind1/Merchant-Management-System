package team1.merchant.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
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
import team1.merchant.shop.config.ApplicationItemInitializer;
import team1.merchant.shop.dto.ApplicationAuditRequest;
import team1.merchant.shop.dto.ApplicationDetailView;
import team1.merchant.shop.dto.ApplicationResponse;
import team1.merchant.shop.dto.ApplicationSubmitRequest;
import team1.merchant.shop.dto.PendingApplicationView;
import team1.merchant.shop.entity.ApplicationAuditItem;
import team1.merchant.shop.entity.ApplicationItem;
import team1.merchant.shop.entity.MerchantApplication;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.entity.MerchantQualification;
import team1.merchant.shop.enums.ApplicationStatus;
import team1.merchant.shop.enums.AuditResult;
import team1.merchant.shop.enums.MerchantStatus;
import team1.merchant.shop.enums.QualificationType;
import team1.merchant.shop.mapper.ApplicationAuditItemMapper;
import team1.merchant.shop.mapper.ApplicationItemMapper;
import team1.merchant.shop.mapper.MerchantApplicationMapper;
import team1.merchant.shop.mapper.MerchantProfileMapper;
import team1.merchant.shop.mapper.MerchantQualificationMapper;
import team1.merchant.shop.service.ShopApplicationService;
import team1.merchant.shop.service.ShopProfileService;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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
 *
 * <p>管理端详情从该申请版本的 {@code snapshot} 解析，不读当前商家档案；
 * 待审核项定义来自 {@code application_item}（只读配置）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopApplicationServiceImpl implements ShopApplicationService {

    private static final int MAX_OPINION_LENGTH = 1000;
    private static final int MAX_ITEM_OPINION_LENGTH = 500;
    private static final String ID_CARD_MASK = "******";
    private static final List<String> GROUP_ORDER = List.of("SUBJECT", "BUSINESS", "QUALIFICATION", "LOCATION");
    private static final String MSG_SNAPSHOT_MISSING = "申请快照为空，无法展示本次提交资料";
    private static final String MSG_SNAPSHOT_INVALID = "申请快照格式异常，无法解析本次提交资料";

    private final MerchantProfileMapper merchantProfileMapper;
    private final MerchantApplicationMapper merchantApplicationMapper;
    private final ApplicationAuditItemMapper applicationAuditItemMapper;
    private final MerchantQualificationMapper merchantQualificationMapper;
    private final ApplicationItemMapper applicationItemMapper;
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
    public ApplicationDetailView audit(Long adminId, Long applicationId, ApplicationAuditRequest request) {
        MerchantApplication application = merchantApplicationMapper.selectById(applicationId);
        if (application == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "入驻申请不存在");
        }
        if (!ApplicationStatus.WAIT_AUDIT.name().equals(application.getStatus())) {
            throw new BizException(ErrorCode.MERCHANT_STATUS_ILLEGAL, "该申请已审核，不能重复审核");
        }

        // 以启用中的资料项配置为准：必须逐项覆盖且仅覆盖一次，名称/分组/排序由配置派生
        List<ApplicationItem> configuredItems = loadEnabledItems();
        Map<Long, ApplicationItem> itemById = configuredItems.stream()
                .collect(Collectors.toMap(ApplicationItem::getId, Function.identity()));
        Map<Long, ApplicationAuditRequest.AuditItem> requested = new HashMap<>();
        for (ApplicationAuditRequest.AuditItem item : request.items()) {
            if (item.itemId() == null || !itemById.containsKey(item.itemId())) {
                throw new BizException(ErrorCode.PARAM_INVALID, "资料项不存在或未启用：" + item.itemId());
            }
            if (requested.put(item.itemId(), item) != null) {
                throw new BizException(ErrorCode.PARAM_INVALID,
                        "资料项重复提交：" + itemById.get(item.itemId()).getItemName());
            }
        }
        for (ApplicationItem configured : configuredItems) {
            if (!requested.containsKey(configured.getId())) {
                throw new BizException(ErrorCode.PARAM_INVALID, "缺少资料项审核结论：" + configured.getItemName());
            }
        }

        boolean allPass = true;
        List<ApplicationItem> sortedItems = sortItems(configuredItems);
        int index = 0;
        for (ApplicationItem configured : sortedItems) {
            ApplicationAuditRequest.AuditItem item = requested.get(configured.getId());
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
                            "不通过的资料项必须填写意见：" + configured.getItemName());
                }
            }
            ApplicationAuditItem auditItem = new ApplicationAuditItem();
            auditItem.setApplicationId(application.getId());
            auditItem.setMerchantId(application.getMerchantId());
            auditItem.setItemId(configured.getId());
            auditItem.setItemGroup(configured.getItemGroup());
            auditItem.setItemCode(configured.getItemCode());
            auditItem.setItemName(configured.getItemName());
            auditItem.setResult(result.name());
            auditItem.setOpinion(truncate(item.opinion(), MAX_ITEM_OPINION_LENGTH));
            auditItem.setSortNo(index);
            applicationAuditItemMapper.insert(auditItem);
            index++;
        }

        // 规格 5.2.2：驳回时由系统自动汇总所有不通过项意见，因此驳回时不允许填写总体意见覆盖
        if (!allPass && StringUtils.hasText(request.overallOpinion())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "驳回时不能填写总体意见，系统会自动汇总不通过项意见");
        }
        String opinion = allPass ? truncate(request.overallOpinion(), MAX_OPINION_LENGTH) : rejectOpinion(sortedItems, requested);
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
        return buildDetail(profile, application, configuredItems);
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
    public ApplicationDetailView adminDetail(Long applicationId) {
        MerchantApplication application = merchantApplicationMapper.selectById(applicationId);
        if (application == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "入驻申请不存在");
        }
        MerchantProfile profile = shopProfileService.requireByMerchantId(application.getMerchantId());
        return buildDetail(profile, application, loadEnabledItems());
    }

    @Override
    public List<ApplicationDetailView> adminHistory(Long merchantId) {
        MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
        List<MerchantApplication> applications = merchantApplicationMapper.selectList(
                new LambdaQueryWrapper<MerchantApplication>()
                        .eq(MerchantApplication::getMerchantId, merchantId)
                        .orderByDesc(MerchantApplication::getSubmitVersion));
        if (applications.isEmpty()) {
            return List.of();
        }
        List<ApplicationItem> items = loadEnabledItems();
        List<ApplicationDetailView> views = new ArrayList<>(applications.size());
        for (MerchantApplication application : applications) {
            views.add(buildDetail(profile, application, items));
        }
        return views;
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

    /**
     * 启用中的资料项按固定分组顺序与组内 sortNo 排序；配置缺失时回退到内置种子清单（只读兜底）。
     */
    private List<ApplicationItem> loadEnabledItems() {
        List<ApplicationItem> items = applicationItemMapper.selectList(new LambdaQueryWrapper<ApplicationItem>()
                .eq(ApplicationItem::getEnabled, 1));
        if (items == null || items.isEmpty()) {
            items = new ArrayList<>();
            for (ApplicationItemInitializer.Seed seed : ApplicationItemInitializer.seeds()) {
                ApplicationItem item = new ApplicationItem();
                item.setId(seed.id());
                item.setItemGroup(seed.group());
                item.setItemCode(seed.itemCode());
                item.setItemName(seed.itemName());
                item.setValueType(seed.valueType());
                item.setRequired(seed.required());
                item.setMaxLength(seed.maxLength());
                item.setSortNo(seed.sortNo());
                item.setEnabled(1);
                items.add(item);
            }
        }
        return sortItems(items);
    }

    private List<ApplicationItem> sortItems(List<ApplicationItem> items) {
        List<ApplicationItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator
                .comparingInt((ApplicationItem item) -> groupIndex(item.getItemGroup()))
                .thenComparing(item -> item.getSortNo() == null ? Integer.MAX_VALUE : item.getSortNo())
                .thenComparing(item -> item.getId() == null ? Long.MAX_VALUE : item.getId()));
        return sorted;
    }

    private int groupIndex(String group) {
        int index = GROUP_ORDER.indexOf(group);
        return index < 0 ? GROUP_ORDER.size() : index;
    }

    /**
     * 驳回意见：只由系统按资料项顺序汇总所有不通过项的意见，不再使用 overallOpinion 覆盖。
     */
    private String rejectOpinion(List<ApplicationItem> sortedItems,
                                 Map<Long, ApplicationAuditRequest.AuditItem> requested) {
        String aggregated = sortedItems.stream()
                .map(item -> {
                    ApplicationAuditRequest.AuditItem audit = requested.get(item.getId());
                    if (audit == null || !AuditResult.REJECT.name().equalsIgnoreCase(audit.result())) {
                        return null;
                    }
                    String opinion = audit.opinion() == null ? "" : audit.opinion().trim();
                    return item.getItemName() + "：" + opinion;
                })
                .filter(value -> value != null)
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

    // ===================== 管理端详情组装 =====================

    private ApplicationDetailView buildDetail(MerchantProfile profile, MerchantApplication application,
                                              List<ApplicationItem> configuredItems) {
        String warning = null;
        Map<String, Object> snapshot = null;
        if (!StringUtils.hasText(application.getSnapshot())) {
            warning = MSG_SNAPSHOT_MISSING;
        } else {
            try {
                snapshot = JsonUtils.mapper().readValue(application.getSnapshot(),
                        new TypeReference<Map<String, Object>>() {
                        });
            } catch (Exception e) {
                log.warn("解析入驻申请快照失败 applicationId={}", application.getId(), e);
                warning = MSG_SNAPSHOT_INVALID;
            }
        }
        boolean snapshotAvailable = snapshot != null;

        Map<String, Object> subject = section(snapshot, "SUBJECT");
        Map<String, Object> business = section(snapshot, "BUSINESS");
        Map<String, Object> location = section(snapshot, "LOCATION");
        List<ApplicationDetailView.QualificationView> qualifications = parseQualifications(snapshot);

        List<ApplicationAuditItem> results = auditItems(application);
        Map<String, ApplicationItem> itemByCode = configuredItems.stream()
                .collect(Collectors.toMap(ApplicationItem::getItemCode, Function.identity(), (a, b) -> a));

        List<ApplicationDetailView.AuditItemDefView> auditItemViews = configuredItems.stream()
                .map(item -> toAuditItemDef(item, subject, business, location, qualifications))
                .toList();
        List<ApplicationDetailView.AuditResultView> resultViews = results.stream()
                .map(result -> {
                    ApplicationItem configured = itemByCode.get(result.getItemCode());
                    Long itemId = result.getItemId() != null ? result.getItemId()
                            : (configured == null ? null : configured.getId());
                    return new ApplicationDetailView.AuditResultView(
                            itemId, result.getItemGroup(), result.getItemCode(), result.getItemName(),
                            result.getResult(), result.getOpinion(), result.getSortNo());
                })
                .toList();

        return new ApplicationDetailView(
                profile.getId(),
                profile.getStatus(),
                application.getId(),
                application.getSubmitVersion(),
                application.getStatus(),
                application.getSubmitTime(),
                application.getAuditTime(),
                application.getAuditOpinion(),
                application.getAuditorId(),
                null,
                text(business, "shopName"),
                text(subject, "operatorName"),
                text(subject, "idCard"),
                text(subject, "contactPhone"),
                text(business, "categoryCode"),
                text(business, "areaCode"),
                text(business, "intro"),
                text(location, "address"),
                text(location, "stallMark"),
                decimal(location, "lng"),
                decimal(location, "lat"),
                qualifications,
                auditItemViews,
                resultViews,
                snapshotAvailable,
                warning);
    }

    private ApplicationDetailView.AuditItemDefView toAuditItemDef(
            ApplicationItem item, Map<String, Object> subject, Map<String, Object> business,
            Map<String, Object> location, List<ApplicationDetailView.QualificationView> qualifications) {
        String group = item.getItemGroup();
        String code = item.getItemCode();
        String value = null;
        Long fileId = null;
        String certNo = null;
        LocalDate expireDate = null;
        if ("SUBJECT".equals(group)) {
            value = text(subject, snapshotKey(code));
        } else if ("BUSINESS".equals(group)) {
            value = text(business, snapshotKey(code));
        } else if ("LOCATION".equals(group)) {
            value = text(location, snapshotKey(code));
        } else if ("QUALIFICATION".equals(group)) {
            for (ApplicationDetailView.QualificationView qual : qualifications) {
                if (code.equalsIgnoreCase(qual.qualType())) {
                    fileId = qual.fileId();
                    certNo = qual.certNo();
                    expireDate = qual.expireDate();
                    break;
                }
            }
        }
        return new ApplicationDetailView.AuditItemDefView(
                item.getId(), group, code, item.getItemName(), item.getValueType(),
                Integer.valueOf(1).equals(item.getRequired()), item.getMaxLength(),
                item.getSortNo() == null ? 0 : item.getSortNo(),
                value, fileId, certNo, expireDate);
    }

    /**
     * 资料项编码与快照字段的固定对应（与 ApplicationItemInitializer 注释一致）。
     */
    private String snapshotKey(String itemCode) {
        return switch (itemCode) {
            case "OPERATOR_NAME" -> "operatorName";
            case "ID_CARD" -> "idCard";
            case "CONTACT_PHONE" -> "contactPhone";
            case "SHOP_NAME" -> "shopName";
            case "CATEGORY_CODE" -> "categoryCode";
            case "AREA_CODE" -> "areaCode";
            case "INTRO" -> "intro";
            case "ADDRESS" -> "address";
            case "LNG" -> "lng";
            case "LAT" -> "lat";
            case "STALL_MARK" -> "stallMark";
            default -> itemCode;
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> section(Map<String, Object> snapshot, String group) {
        if (snapshot == null) {
            return Map.of();
        }
        Object value = snapshot.get(group);
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private List<ApplicationDetailView.QualificationView> parseQualifications(Map<String, Object> snapshot) {
        if (snapshot == null) {
            return List.of();
        }
        Object value = snapshot.get("QUALIFICATION");
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<ApplicationDetailView.QualificationView> views = new ArrayList<>();
        for (Object entry : list) {
            if (!(entry instanceof Map<?, ?> map)) {
                continue;
            }
            String qualType = text(map, "qualType");
            Long fileId = longValue(map.get("fileId"));
            String certNo = text(map, "certNo");
            LocalDate expireDate = dateValue(map.get("expireDate"));
            if (qualType != null || fileId != null) {
                views.add(new ApplicationDetailView.QualificationView(qualType, fileId, certNo, expireDate));
            }
        }
        return views;
    }

    private Long longValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDate dateValue(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.length() > 10 ? text.substring(0, 10) : text);
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal decimal(Map<?, ?> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String text(Map<?, ?> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
