package team1.merchant.inspection.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.common.util.JsonUtils;
import team1.merchant.inspection.dto.AdminInspectionRecordRow;
import team1.merchant.inspection.dto.AdminRectificationDetail;
import team1.merchant.inspection.dto.AdminRectificationSummary;
import team1.merchant.inspection.dto.InspectionRecordView;
import team1.merchant.inspection.dto.PlanGenerateRequest;
import team1.merchant.inspection.dto.RecordSubmitRequest;
import team1.merchant.inspection.dto.RectificationSubmitRequest;
import team1.merchant.inspection.dto.RectificationView;
import team1.merchant.inspection.dto.TemplateSaveRequest;
import team1.merchant.inspection.entity.InspectionPlan;
import team1.merchant.inspection.entity.InspectionRecord;
import team1.merchant.inspection.entity.InspectionRecordItem;
import team1.merchant.inspection.entity.InspectionTemplate;
import team1.merchant.inspection.entity.InspectionTemplateItem;
import team1.merchant.inspection.entity.Rectification;
import team1.merchant.inspection.entity.RectificationSubmission;
import team1.merchant.inspection.enums.InspectionConstants;
import team1.merchant.inspection.mapper.InspectionPlanMapper;
import team1.merchant.inspection.mapper.InspectionRecordItemMapper;
import team1.merchant.inspection.mapper.InspectionRecordMapper;
import team1.merchant.inspection.mapper.InspectionTemplateItemMapper;
import team1.merchant.inspection.mapper.InspectionTemplateMapper;
import team1.merchant.inspection.mapper.RectificationMapper;
import team1.merchant.inspection.mapper.RectificationSubmissionMapper;
import team1.merchant.inspection.service.InspectionService;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.shop.entity.MerchantProfile;
import team1.merchant.shop.service.ShopProfileService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
/**
 * 巡检与整改实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InspectionServiceImpl implements InspectionService {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;
    private static final int MAX_WEEKS = 8;

    private final InspectionTemplateMapper templateMapper;
    private final InspectionTemplateItemMapper templateItemMapper;
    private final InspectionPlanMapper planMapper;
    private final InspectionRecordMapper recordMapper;
    private final InspectionRecordItemMapper recordItemMapper;
    private final RectificationMapper rectificationMapper;
    private final RectificationSubmissionMapper submissionMapper;
    private final ShopProfileService shopProfileService;
    private final NotifyService notifyService;

    // ===================== 模板 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveTemplate(Long adminId, Long templateId, TemplateSaveRequest request) {
        InspectionTemplate template;
        if (templateId == null) {
            template = new InspectionTemplate();
            template.setName(request.name().trim());
            template.setRemark(request.remark());
            template.setStatus("ENABLED");
            template.setCreatorId(adminId);
            templateMapper.insert(template);
        } else {
            template = templateMapper.selectById(templateId);
            if (template == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "巡检模板不存在");
            }
            template.setName(request.name().trim());
            template.setRemark(request.remark());
            templateMapper.updateById(template);
            templateItemMapper.delete(new LambdaQueryWrapper<InspectionTemplateItem>()
                    .eq(InspectionTemplateItem::getTemplateId, templateId));
        }
        if (request.items() != null) {
            int sort = 0;
            for (TemplateSaveRequest.Item item : request.items()) {
                InspectionTemplateItem entity = new InspectionTemplateItem();
                entity.setTemplateId(template.getId());
                entity.setItemName(item.itemName().trim());
                entity.setStandard(item.standard());
                entity.setSortNo(item.sortNo() == null ? sort : item.sortNo());
                templateItemMapper.insert(entity);
                sort++;
            }
        }
        return template.getId();
    }

    @Override
    public List<InspectionTemplate> listTemplates() {
        return templateMapper.selectList(new LambdaQueryWrapper<InspectionTemplate>()
                .orderByDesc(InspectionTemplate::getCreateTime));
    }

    @Override
    public List<InspectionTemplateItem> listTemplateItems(Long templateId) {
        return templateItemMapper.selectList(new LambdaQueryWrapper<InspectionTemplateItem>()
                .eq(InspectionTemplateItem::getTemplateId, templateId)
                .orderByAsc(InspectionTemplateItem::getSortNo));
    }

    // ===================== 计划 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generatePlans(Long adminId, PlanGenerateRequest request) {
        if (request.merchantIds() == null || request.merchantIds().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择商家");
        }
        int weeks = request.weeks() == null ? 1 : Math.min(Math.max(request.weeks(), 1), MAX_WEEKS);
        int inserted = 0;
        for (int week = 0; week < weeks; week++) {
            LocalDate planDate = request.planDate().plusWeeks(week);
            for (Long merchantId : request.merchantIds()) {
                InspectionPlan plan = new InspectionPlan();
                plan.setPlanDate(planDate);
                plan.setMerchantId(merchantId);
                plan.setTemplateId(request.templateId());
                plan.setInspectorId(request.inspectorId());
                plan.setStatus(InspectionConstants.PLAN_WAIT);
                plan.setNotified(0);
                try {
                    planMapper.insert(plan);
                    inserted++;
                } catch (DuplicateKeyException e) {
                    // 同日同商家已有计划：命中唯一键直接跳过（按周批量生成可重复点击）
                    log.debug("巡检计划已存在，跳过 merchantId={} date={}", merchantId, planDate);
                }
            }
        }
        return inserted;
    }

    @Override
    public List<InspectionPlan> listPlans(LocalDate planDate) {
        return planMapper.selectList(new LambdaQueryWrapper<InspectionPlan>()
                .eq(planDate != null, InspectionPlan::getPlanDate, planDate)
                .orderByAsc(InspectionPlan::getPlanDate)
                .orderByAsc(InspectionPlan::getMerchantId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int remindTomorrow() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        List<InspectionPlan> plans = planMapper.selectList(new LambdaQueryWrapper<InspectionPlan>()
                .eq(InspectionPlan::getPlanDate, tomorrow)
                .eq(InspectionPlan::getNotified, 0)
                .last("limit 200"));
        int reminded = 0;
        for (InspectionPlan plan : plans) {
            int rows = planMapper.update(null, new LambdaUpdateWrapper<InspectionPlan>()
                    .eq(InspectionPlan::getId, plan.getId())
                    .eq(InspectionPlan::getNotified, 0)
                    .set(InspectionPlan::getNotified, 1));
            if (rows == 0) {
                continue;
            }
            MerchantProfile profile = shopProfileService.requireByMerchantId(plan.getMerchantId());
            notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                    NotifyConstants.MSG_INSPECTION, "明日将被巡检",
                    "请准备证照、卫生与价格公示等材料", NotifyConstants.BIZ_INSPECTION, plan.getId());
            reminded++;
        }
        return reminded;
    }

    // ===================== 记录 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitRecord(Long adminId, RecordSubmitRequest request) {
        InspectionPlan plan = null;
        if (request.planId() != null) {
            plan = planMapper.selectById(request.planId());
            if (plan == null || !plan.getMerchantId().equals(request.merchantId())) {
                throw new BizException(ErrorCode.NOT_FOUND, "巡检计划不存在");
            }
            // 一条巡检计划只对应一条巡检记录：只允许在 WAIT_EXEC 时提交
            if (!InspectionConstants.PLAN_WAIT.equals(plan.getStatus())) {
                throw new BizException(ErrorCode.INSPECTION_PLAN_NOT_EXECUTABLE);
            }
            Long existing = recordMapper.selectCount(new LambdaQueryWrapper<InspectionRecord>()
                    .eq(InspectionRecord::getPlanId, plan.getId()));
            if (existing != null && existing > 0) {
                throw new BizException(ErrorCode.INSPECTION_RECORD_EXISTS);
            }
        }

        boolean anyFail = request.items().stream()
                .anyMatch(item -> InspectionConstants.RESULT_FAIL.equalsIgnoreCase(item.result()));
        LocalDateTime now = LocalDateTime.now();
        InspectionRecord record = new InspectionRecord();
        record.setPlanId(request.planId());
        record.setMerchantId(request.merchantId());
        record.setInspectorId(adminId);
        record.setInspectTime(now);
        record.setResult(anyFail ? InspectionConstants.RESULT_FAIL : InspectionConstants.RESULT_PASS);
        record.setScore(request.score());
        record.setRemark(request.remark());
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            // 并发提交时由 uk_record_plan 兜底：一条计划只允许一条巡检记录
            throw new BizException(ErrorCode.INSPECTION_RECORD_EXISTS);
        }

        List<String> problems = new ArrayList<>();        int sort = 0;
        for (RecordSubmitRequest.Item item : request.items()) {
            String result = normalizeItemResult(item.result());
            if (InspectionConstants.RESULT_FAIL.equals(result) && !StringUtils.hasText(item.problemDesc())) {
                throw new BizException(ErrorCode.PARAM_INVALID, "不通过项需填写问题描述：" + item.itemName());
            }
            InspectionRecordItem entity = new InspectionRecordItem();
            entity.setRecordId(record.getId());
            entity.setTemplateItemId(item.templateItemId());
            entity.setItemName(item.itemName());
            entity.setResult(result);
            entity.setProblemDesc(item.problemDesc());
            entity.setPhotoIds(item.photoIds() == null || item.photoIds().isEmpty()
                    ? null : JsonUtils.toJson(item.photoIds()));
            entity.setSortNo(item.sortNo() == null ? sort : item.sortNo());
            recordItemMapper.insert(entity);
            if (InspectionConstants.RESULT_FAIL.equals(result)) {
                problems.add(item.itemName() + "：" + item.problemDesc());
            }
            sort++;
        }

        Long rectificationId = null;
        if (anyFail) {
            rectificationId = createRectification(record.getMerchantId(),
                    InspectionConstants.SOURCE_INSPECTION, record.getId(),
                    String.join("；", problems), "请按问题清单整改并在截止时间前提交材料",
                    now.plusDays(InspectionConstants.RECTIFY_DAYS));
            if (plan != null) {
                // 一计划一记录：只有 WAIT_EXEC 可提交，条件更新防并发
                int rows = planMapper.update(null, new LambdaUpdateWrapper<InspectionPlan>()
                        .eq(InspectionPlan::getId, plan.getId())
                        .eq(InspectionPlan::getStatus, InspectionConstants.PLAN_WAIT)
                        .set(InspectionPlan::getStatus, InspectionConstants.PLAN_RECTIFYING));
                if (rows == 0) {
                    throw new BizException(ErrorCode.INSPECTION_PLAN_NOT_EXECUTABLE);
                }
            }
            notifyService.writeInApp(merchantAccount(record.getMerchantId()), Role.MERCHANT,
                    NotifyConstants.MSG_INSPECTION, "巡检不通过，需整改",
                    String.join("；", problems), NotifyConstants.BIZ_INSPECTION, record.getId());
        } else if (plan != null) {
            int rows = planMapper.update(null, new LambdaUpdateWrapper<InspectionPlan>()
                    .eq(InspectionPlan::getId, plan.getId())
                    .eq(InspectionPlan::getStatus, InspectionConstants.PLAN_WAIT)
                    .set(InspectionPlan::getStatus, InspectionConstants.PLAN_CLOSED));
            if (rows == 0) {
                throw new BizException(ErrorCode.INSPECTION_PLAN_NOT_EXECUTABLE);
            }
        }
        log.info("巡检记录提交 recordId={} result={} rectificationId={}",
                record.getId(), record.getResult(), rectificationId);
        return record.getId();
    }

    // ===================== 商家端 =====================

    @Override
    public PageResult<InspectionRecordView> merchantRecords(Long merchantId, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<InspectionRecord> result = recordMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<InspectionRecord>()
                        .eq(InspectionRecord::getMerchantId, merchantId)
                        .orderByDesc(InspectionRecord::getInspectTime));
        List<Long> recordIds = result.getRecords().stream().map(InspectionRecord::getId).toList();
        Map<Long, List<InspectionRecordItem>> itemsByRecord = new HashMap<>();
        if (!recordIds.isEmpty()) {
            for (InspectionRecordItem item : recordItemMapper.selectList(
                    new LambdaQueryWrapper<InspectionRecordItem>()
                            .in(InspectionRecordItem::getRecordId, recordIds)
                            .orderByAsc(InspectionRecordItem::getSortNo))) {
                itemsByRecord.computeIfAbsent(item.getRecordId(), key -> new ArrayList<>()).add(item);
            }
        }
        List<InspectionRecordView> views = result.getRecords().stream()
                .map(record -> toRecordView(record, itemsByRecord.getOrDefault(record.getId(), List.of())))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public InspectionRecordView recordDetail(Long merchantId, Long recordId) {
        InspectionRecord record = recordMapper.selectById(recordId);
        if (record == null || !record.getMerchantId().equals(merchantId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "巡检记录不存在");
        }
        List<InspectionRecordItem> items = recordItemMapper.selectList(
                new LambdaQueryWrapper<InspectionRecordItem>()
                        .eq(InspectionRecordItem::getRecordId, recordId)
                        .orderByAsc(InspectionRecordItem::getSortNo));
        return toRecordView(record, items);
    }

    @Override
    public PageResult<RectificationView> merchantRectifications(Long merchantId, String status,
                                                                int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<Rectification> result = rectificationMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<Rectification>()
                        .eq(Rectification::getMerchantId, merchantId)
                        .eq(StringUtils.hasText(status), Rectification::getStatus, status)
                        .orderByDesc(Rectification::getCreateTime));
        List<RectificationView> views = result.getRecords().stream()
                .map(item -> toRectificationView(item, List.of()))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public RectificationView rectificationDetail(Long merchantId, Long rectificationId) {
        Rectification rectification = requireRectification(merchantId, rectificationId);
        List<RectificationSubmission> submissions = submissionMapper.selectList(
                new LambdaQueryWrapper<RectificationSubmission>()
                        .eq(RectificationSubmission::getRectificationId, rectificationId)
                        .orderByAsc(RectificationSubmission::getSubmitTime));
        return toRectificationView(rectification, submissions);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitRectification(Long merchantId, Long rectificationId, RectificationSubmitRequest request) {
        Rectification rectification = requireRectification(merchantId, rectificationId);
        if (!InspectionConstants.RECT_WAIT_SUBMIT.equals(rectification.getStatus())) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "当前状态不可提交整改材料");
        }
        int submitNo = (rectification.getSubmitCount() == null ? 0 : rectification.getSubmitCount()) + 1;
        RectificationSubmission submission = new RectificationSubmission();
        submission.setRectificationId(rectificationId);
        submission.setMerchantId(merchantId);
        submission.setSubmitNo(submitNo);
        submission.setContent(request.content());
        submission.setFileIds(request.fileIds() == null || request.fileIds().isEmpty()
                ? null : JsonUtils.toJson(request.fileIds()));
        submission.setSubmitTime(LocalDateTime.now());
        submissionMapper.insert(submission);

        rectificationMapper.update(null, new LambdaUpdateWrapper<Rectification>()
                .eq(Rectification::getId, rectificationId)
                .set(Rectification::getStatus, InspectionConstants.RECT_WAIT_REVIEW)
                .set(Rectification::getSubmitCount, submitNo)
                .set(Rectification::getLastSubmitTime, LocalDateTime.now())
                .setSql("version = version + 1"));
    }

    // ===================== 复核 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewRectification(Long adminId, Long rectificationId, boolean pass, String opinion) {
        Rectification rectification = rectificationMapper.selectById(rectificationId);
        if (rectification == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "整改任务不存在");
        }
        if (!InspectionConstants.RECT_WAIT_REVIEW.equals(rectification.getStatus())) {
            throw new BizException(ErrorCode.ORDER_STATUS_ILLEGAL, "当前状态不可复核");
        }
        if (!pass && !StringUtils.hasText(opinion)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "退回必须填写意见");
        }
        RectificationSubmission latest = submissionMapper.selectOne(
                new LambdaQueryWrapper<RectificationSubmission>()
                        .eq(RectificationSubmission::getRectificationId, rectificationId)
                        .orderByDesc(RectificationSubmission::getSubmitTime)
                        .last("limit 1"));
        if (latest == null) {
            throw new BizException(ErrorCode.RECTIFICATION_NOT_SUBMITTED);
        }
        LocalDateTime now = LocalDateTime.now();
        submissionMapper.update(null, new LambdaUpdateWrapper<RectificationSubmission>()
                .eq(RectificationSubmission::getId, latest.getId())
                .set(RectificationSubmission::getReviewResult,
                        pass ? InspectionConstants.REVIEW_PASS : InspectionConstants.REVIEW_REJECT)
                .set(RectificationSubmission::getReviewerId, adminId)
                .set(RectificationSubmission::getReviewOpinion, opinion)
                .set(RectificationSubmission::getReviewTime, now));

        LambdaUpdateWrapper<Rectification> wrapper = new LambdaUpdateWrapper<Rectification>()
                .eq(Rectification::getId, rectificationId)
                .set(Rectification::getReviewerId, adminId)
                .set(Rectification::getReviewTime, now);
        if (pass) {
            wrapper.set(Rectification::getStatus, InspectionConstants.RECT_CLOSED)
                    .setSql("version = version + 1");
        } else {
            // 退回并重新计时（5.5.4）
            wrapper.set(Rectification::getStatus, InspectionConstants.RECT_WAIT_SUBMIT)
                    .set(Rectification::getDeadline, now.plusDays(InspectionConstants.RECTIFY_DAYS))
                    .setSql("version = version + 1, reject_count = reject_count + 1");
        }
        rectificationMapper.update(null, wrapper);

        if (InspectionConstants.SOURCE_INSPECTION.equals(rectification.getSourceType())) {
            InspectionRecord record = recordMapper.selectById(rectification.getSourceId());
            if (record != null && record.getPlanId() != null) {
                updatePlanStatus(record.getPlanId(),
                        pass ? InspectionConstants.PLAN_CLOSED : InspectionConstants.PLAN_RECTIFYING);
            }
        }
        notifyService.writeInApp(merchantAccount(rectification.getMerchantId()), Role.MERCHANT,
                NotifyConstants.MSG_INSPECTION, "整改复核结果",
                pass ? "整改已通过，任务闭环" : "整改被退回：" + opinion,
                NotifyConstants.BIZ_INSPECTION, rectificationId);
    }

    // ===================== 投诉联动 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRectificationFromComplaint(Long merchantId, Long complaintId, String problem,
                                                 LocalDateTime deadline) {
        Long rectificationId = createRectification(merchantId, InspectionConstants.SOURCE_COMPLAINT,
                complaintId, problem, "请按投诉处理意见完成整改并提交材料",
                deadline == null ? LocalDateTime.now().plusDays(InspectionConstants.RECTIFY_DAYS) : deadline);
        notifyService.writeInApp(merchantAccount(merchantId), Role.MERCHANT,
                NotifyConstants.MSG_COMPLAINT, "投诉处理：需整改",
                problem, NotifyConstants.BIZ_COMPLAINT, complaintId);
        return rectificationId;
    }

    @Override
    public PageResult<RectificationView> adminRectifications(String status, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<Rectification> result = rectificationMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<Rectification>()
                        .eq(StringUtils.hasText(status), Rectification::getStatus, status)
                        .orderByDesc(Rectification::getCreateTime));
        List<RectificationView> views = result.getRecords().stream()
                .map(item -> toRectificationView(item, List.of()))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public PageResult<AdminRectificationSummary> adminRectificationRows(String status, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<Rectification> result = rectificationMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<Rectification>()
                        .eq(StringUtils.hasText(status), Rectification::getStatus, status)
                        .orderByDesc(Rectification::getCreateTime));
        List<Long> ids = result.getRecords().stream().map(Rectification::getId).toList();
        Map<Long, RectificationView.SubmissionView> latest = latestSubmissionByRectification(ids);
        List<AdminRectificationSummary> rows = result.getRecords().stream()
                .map(item -> new AdminRectificationSummary(
                        item.getId(), item.getMerchantId(), item.getSourceType(), item.getSourceId(),
                        item.getProblemDesc(), item.getRequirement(), item.getDeadline(), item.getStatus(),
                        item.getSubmitCount() == null ? 0 : item.getSubmitCount(),
                        item.getRejectCount() == null ? 0 : item.getRejectCount(),
                        item.getLastSubmitTime(), latest.get(item.getId())))
                .toList();
        return PageResult.of(rows, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public AdminRectificationDetail adminRectificationDetail(Long rectificationId) {
        Rectification rectification = rectificationMapper.selectById(rectificationId);
        if (rectification == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "整改任务不存在");
        }
        List<RectificationSubmission> submissions = submissionMapper.selectList(
                new LambdaQueryWrapper<RectificationSubmission>()
                        .eq(RectificationSubmission::getRectificationId, rectificationId)
                        .orderByAsc(RectificationSubmission::getSubmitTime));
        RectificationView view = toRectificationView(rectification, submissions);
        return new AdminRectificationDetail(
                view.id(), view.merchantId(), view.sourceType(), view.sourceId(),
                view.problemDesc(), view.requirement(), view.deadline(), view.status(),
                view.submitCount(), view.rejectCount(), view.lastSubmitTime(), view.submissions());
    }

    @Override
    public PageResult<AdminInspectionRecordRow> adminRecords(Long merchantId, Long planId, String result,
                                                              LocalDate start, LocalDate end, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<InspectionRecord> records = recordMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<InspectionRecord>()
                        .eq(merchantId != null, InspectionRecord::getMerchantId, merchantId)
                        .eq(planId != null, InspectionRecord::getPlanId, planId)
                        .eq(StringUtils.hasText(result), InspectionRecord::getResult, result)
                        .ge(start != null, InspectionRecord::getInspectTime,
                                start == null ? null : start.atStartOfDay())
                        .lt(end != null, InspectionRecord::getInspectTime,
                                end == null ? null : end.plusDays(1).atStartOfDay())
                        .orderByDesc(InspectionRecord::getInspectTime));
        List<Long> recordIds = records.getRecords().stream().map(InspectionRecord::getId).toList();
        Map<Long, List<InspectionRecordItem>> itemsByRecord = new HashMap<>();
        if (!recordIds.isEmpty()) {
            for (InspectionRecordItem item : recordItemMapper.selectList(
                    new LambdaQueryWrapper<InspectionRecordItem>()
                            .in(InspectionRecordItem::getRecordId, recordIds)
                            .orderByAsc(InspectionRecordItem::getSortNo))) {
                itemsByRecord.computeIfAbsent(item.getRecordId(), key -> new ArrayList<>()).add(item);
            }
        }
        List<AdminInspectionRecordRow> rows = records.getRecords().stream()
                .map(record -> toAdminRecordRow(record,
                        itemsByRecord.getOrDefault(record.getId(), List.of())))
                .toList();
        return PageResult.of(rows, records.getTotal(), pageNo, pageSize);
    }

    @Override
    public AdminInspectionRecordRow adminRecordDetail(Long recordId) {
        InspectionRecord record = recordMapper.selectById(recordId);
        if (record == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "巡检记录不存在");
        }
        List<InspectionRecordItem> items = recordItemMapper.selectList(
                new LambdaQueryWrapper<InspectionRecordItem>()
                        .eq(InspectionRecordItem::getRecordId, recordId)
                        .orderByAsc(InspectionRecordItem::getSortNo));
        return toAdminRecordRow(record, items);
    }

    private AdminInspectionRecordRow toAdminRecordRow(InspectionRecord record,
                                                     List<InspectionRecordItem> items) {
        return new AdminInspectionRecordRow(
                record.getId(), record.getPlanId(), record.getMerchantId(), record.getInspectorId(),
                record.getInspectTime(), record.getResult(), record.getScore(), record.getRemark(),
                items.stream().map(item -> new InspectionRecordView.ItemView(
                        item.getItemName(), item.getResult(), item.getProblemDesc(),
                        parseIds(item.getPhotoIds()))).toList());
    }

    /**
     * 按当前页整改 ID 批量取每条的最新一次提交，避免 N+1。
     */
    private Map<Long, RectificationView.SubmissionView> latestSubmissionByRectification(List<Long> rectificationIds) {
        Map<Long, RectificationView.SubmissionView> latest = new HashMap<>();
        if (rectificationIds == null || rectificationIds.isEmpty()) {
            return latest;
        }
        List<RectificationSubmission> submissions = submissionMapper.selectList(
                new LambdaQueryWrapper<RectificationSubmission>()
                        .in(RectificationSubmission::getRectificationId, rectificationIds)
                        .orderByDesc(RectificationSubmission::getSubmitTime)
                        .orderByDesc(RectificationSubmission::getSubmitNo));
        for (RectificationSubmission item : submissions) {
            latest.putIfAbsent(item.getRectificationId(), new RectificationView.SubmissionView(
                    item.getSubmitNo() == null ? 0 : item.getSubmitNo(),
                    item.getContent(), parseIds(item.getFileIds()), item.getSubmitTime(),
                    item.getReviewResult(), item.getReviewOpinion(), item.getReviewTime()));
        }
        return latest;
    }

    // ===================== 内部方法 =====================

    private Long createRectification(Long merchantId, String sourceType, Long sourceId,
                                     String problem, String requirement, LocalDateTime deadline) {
        Rectification rectification = new Rectification();
        rectification.setMerchantId(merchantId);
        rectification.setSourceType(sourceType);
        rectification.setSourceId(sourceId);
        rectification.setProblemDesc(problem);
        rectification.setRequirement(requirement);
        rectification.setDeadline(deadline);
        rectification.setStatus(InspectionConstants.RECT_WAIT_SUBMIT);
        rectification.setSubmitCount(0);
        rectification.setRejectCount(0);
        rectificationMapper.insert(rectification);
        return rectification.getId();
    }

    private void updatePlanStatus(Long planId, String status) {
        planMapper.update(null, new LambdaUpdateWrapper<InspectionPlan>()
                .eq(InspectionPlan::getId, planId)
                .set(InspectionPlan::getStatus, status));
    }

    private Rectification requireRectification(Long merchantId, Long rectificationId) {
        Rectification rectification = rectificationMapper.selectById(rectificationId);
        if (rectification == null || !rectification.getMerchantId().equals(merchantId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "整改任务不存在");
        }
        return rectification;
    }

    private Long merchantAccount(Long merchantId) {
        MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
        return profile.getAccountId();
    }

    private String normalizeItemResult(String result) {
        if (!StringUtils.hasText(result)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "巡检结论不能为空");
        }
        String value = result.trim().toUpperCase();
        if (!InspectionConstants.RESULT_PASS.equals(value)
                && !InspectionConstants.RESULT_FAIL.equals(value)
                && !InspectionConstants.RESULT_NA.equals(value)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "巡检结论只能是 PASS / FAIL / NA");
        }
        return value;
    }

    private InspectionRecordView toRecordView(InspectionRecord record, List<InspectionRecordItem> items) {
        return new InspectionRecordView(
                record.getId(),
                record.getPlanId(),
                record.getMerchantId(),
                record.getInspectTime(),
                record.getResult(),
                record.getScore(),
                record.getRemark(),
                items.stream()
                        .map(item -> new InspectionRecordView.ItemView(
                                item.getItemName(), item.getResult(), item.getProblemDesc(),
                                parseIds(item.getPhotoIds())))
                        .toList());
    }

    private RectificationView toRectificationView(Rectification rectification,
                                                  List<RectificationSubmission> submissions) {
        return new RectificationView(
                rectification.getId(),
                rectification.getMerchantId(),
                rectification.getSourceType(),
                rectification.getSourceId(),
                rectification.getProblemDesc(),
                rectification.getRequirement(),
                rectification.getDeadline(),
                rectification.getStatus(),
                rectification.getSubmitCount() == null ? 0 : rectification.getSubmitCount(),
                rectification.getRejectCount() == null ? 0 : rectification.getRejectCount(),
                rectification.getLastSubmitTime(),
                submissions.stream()
                        .map(item -> new RectificationView.SubmissionView(
                                item.getSubmitNo(),
                                item.getContent(),
                                parseIds(item.getFileIds()),
                                item.getSubmitTime(),
                                item.getReviewResult(),
                                item.getReviewOpinion(),
                                item.getReviewTime()))
                        .toList());
    }

    private List<String> parseIds(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return JsonUtils.mapper().readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }
}
