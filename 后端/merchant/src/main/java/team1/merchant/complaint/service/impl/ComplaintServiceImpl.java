package team1.merchant.complaint.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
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
import team1.merchant.complaint.dto.AdminComplaintRow;
import team1.merchant.complaint.dto.AdminComplaintStats;
import team1.merchant.complaint.dto.ComplaintCardView;
import team1.merchant.complaint.dto.ComplaintDetailView;
import team1.merchant.complaint.dto.ComplaintHandleRequest;
import team1.merchant.complaint.dto.ComplaintSubmitRequest;
import team1.merchant.complaint.entity.Complaint;
import team1.merchant.complaint.entity.ComplaintProcess;
import team1.merchant.complaint.enums.ComplaintConstants;
import team1.merchant.complaint.mapper.ComplaintMapper;
import team1.merchant.complaint.mapper.ComplaintProcessMapper;
import team1.merchant.complaint.service.ComplaintService;
import team1.merchant.inspection.service.InspectionService;
import team1.merchant.notify.enums.NotifyConstants;
import team1.merchant.notify.service.NotifyService;
import team1.merchant.shop.service.ShopProfileService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 投诉服务实现。
 *
 * <p>主表存当前态、流水存过程，两者同一事务写入（7.9）；申诉与重开各自只有一次机会
 * （BR-37、BR-38）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComplaintServiceImpl implements ComplaintService {

    private static final int MAX_SUMMARY_LENGTH = 60;
    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;
    /** “即将超时”窗口：6 小时。 */
    private static final int DUE_SOON_HOURS = 6;

    private final ComplaintMapper complaintMapper;
    private final ComplaintProcessMapper complaintProcessMapper;
    private final NotifyService notifyService;
    private final ShopProfileService shopProfileService;
    private final InspectionService inspectionService;

    // ===================== 用户 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(Long accountId, ComplaintSubmitRequest request) {
        String type = ComplaintConstants.normalizeType(request.type());
        String source = normalizeSource(request.source());

        LocalDateTime now = LocalDateTime.now();
        Complaint complaint = new Complaint();
        complaint.setComplaintNo("C" + IdWorker.getIdStr());
        complaint.setAccountId(accountId);
        complaint.setMerchantId(request.merchantId());
        complaint.setOrderId(request.orderId());
        complaint.setSource(source);
        complaint.setType(type);
        complaint.setContent(request.content());
        complaint.setImages(request.images() == null || request.images().isEmpty()
                ? null : JsonUtils.toJson(request.images()));
        complaint.setContactPhone(request.contactPhone());
        complaint.setStatus(ComplaintConstants.WAIT_ACCEPT);
        complaint.setAcceptDeadline(now.plusHours(ComplaintConstants.acceptHours(type)));
        complaint.setHandleDeadline(now.plusHours(ComplaintConstants.handleHours(type)));
        complaint.setUpgraded(0);
        complaint.setReopenCount(0);
        complaint.setAppealCount(0);
        complaintMapper.insert(complaint);

        writeProcess(complaint, ComplaintConstants.ACTION_SUBMIT, ComplaintConstants.OPERATOR_USER,
                accountId, "用户提交投诉", null, complaint.getStatus());
        log.info("投诉提交 complaintId={} type={}", complaint.getId(), type);
        return complaint.getId();
    }

    @Override
    public PageResult<ComplaintCardView> myList(Long accountId, String status, int page, int size) {
        return page(new LambdaQueryWrapper<Complaint>()
                .eq(Complaint::getAccountId, accountId)
                .eq(StringUtils.hasText(status), Complaint::getStatus, status), page, size);
    }

    @Override
    public ComplaintDetailView myDetail(Long accountId, Long complaintId) {
        return buildDetail(requireByAccount(accountId, complaintId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long accountId, Long complaintId, boolean resolved, String remark) {
        Complaint complaint = requireByAccount(accountId, complaintId);
        if (!ComplaintConstants.WAIT_CONFIRM.equals(complaint.getStatus())) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "当前状态不可确认");
        }
        if (resolved) {
            LocalDateTime now = LocalDateTime.now();
            transition(complaint, ComplaintConstants.WAIT_CONFIRM, ComplaintConstants.CLOSED,
                    ComplaintConstants.ACTION_USER_CONFIRM, ComplaintConstants.OPERATOR_USER, accountId,
                    StringUtils.hasText(remark) ? remark : "用户确认解决",
                    wrapper -> wrapper
                            .set(Complaint::getUserConfirmTime, now)
                            .set(Complaint::getCloseTime, now)
                            .set(Complaint::getCloseType, ComplaintConstants.CLOSE_USER_CONFIRM));
            return;
        }
        if (complaint.getReopenCount() != null
                && complaint.getReopenCount() >= ComplaintConstants.MAX_REOPEN) {
            throw new BizException(ErrorCode.COMPLAINT_REOPEN_LIMIT);
        }
        transition(complaint, ComplaintConstants.WAIT_CONFIRM, ComplaintConstants.PROCESSING,
                ComplaintConstants.ACTION_USER_REOPEN, ComplaintConstants.OPERATOR_USER, accountId,
                StringUtils.hasText(remark) ? remark : "用户表示仍有问题",
                wrapper -> wrapper
                        .set(Complaint::getReopenCount, (complaint.getReopenCount() == null ? 0 : complaint.getReopenCount()) + 1)
                        .set(Complaint::getUpgraded, 1)
                        .set(Complaint::getHandleDeadline,
                                LocalDateTime.now().plusHours(ComplaintConstants.handleHours(complaint.getType()))));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long accountId, Long complaintId) {
        Complaint complaint = requireByAccount(accountId, complaintId);
        if (!ComplaintConstants.PROCESSING.equals(complaint.getStatus())) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "当前状态不可撤回");
        }
        transition(complaint, ComplaintConstants.PROCESSING, ComplaintConstants.CLOSED,
                ComplaintConstants.ACTION_USER_WITHDRAW, ComplaintConstants.OPERATOR_USER, accountId,
                "用户撤回投诉",
                wrapper -> wrapper
                        .set(Complaint::getCloseTime, LocalDateTime.now())
                        .set(Complaint::getCloseType, ComplaintConstants.CLOSE_USER_WITHDRAW));
    }

    // ===================== 商家 =====================

    @Override
    public PageResult<ComplaintCardView> merchantList(Long merchantId, String status, int page, int size) {
        return page(new LambdaQueryWrapper<Complaint>()
                .eq(Complaint::getMerchantId, merchantId)
                .eq(StringUtils.hasText(status), Complaint::getStatus, status), page, size);
    }

    @Override
    public ComplaintDetailView merchantDetail(Long merchantId, Long complaintId) {
        return buildDetail(requireByMerchant(merchantId, complaintId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void appeal(Long merchantId, Long complaintId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "申诉理由不能为空");
        }
        Complaint complaint = requireByMerchant(merchantId, complaintId);
        if (complaint.getAppealCount() != null && complaint.getAppealCount() >= ComplaintConstants.MAX_APPEAL) {
            throw new BizException(ErrorCode.COMPLAINT_APPEAL_LIMIT);
        }
        if (complaint.getAppealDeadline() == null
                || complaint.getAppealDeadline().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.COMPLAINT_APPEAL_LIMIT, "已超过申诉期限");
        }
        if (ComplaintConstants.WAIT_ACCEPT.equals(complaint.getStatus())) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "投诉尚未受理，不能申诉");
        }
        String from = complaint.getStatus();
        // 申诉期间不中止原措施：只把投诉拉回处理中，由管理员复核
        int rows = complaintMapper.update(null, new LambdaUpdateWrapper<Complaint>()
                .eq(Complaint::getId, complaintId)
                .eq(Complaint::getStatus, from)
                .set(Complaint::getStatus, ComplaintConstants.PROCESSING)
                .set(Complaint::getAppealCount,
                        (complaint.getAppealCount() == null ? 0 : complaint.getAppealCount()) + 1)
                .setSql("version = version + 1, update_time = now(3)"));
        if (rows == 0) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL);
        }
        writeProcess(complaint, ComplaintConstants.ACTION_MERCHANT_APPEAL,
                ComplaintConstants.OPERATOR_MERCHANT, null, reason, from, ComplaintConstants.PROCESSING);
    }

    // ===================== 管理端 =====================

    @Override
    public PageResult<ComplaintCardView> adminList(String status, String type, Long merchantId,
                                                   LocalDate start, LocalDate end, int page, int size) {
        LambdaQueryWrapper<Complaint> wrapper = new LambdaQueryWrapper<Complaint>()
                .eq(StringUtils.hasText(status), Complaint::getStatus, status)
                .eq(StringUtils.hasText(type), Complaint::getType, type)
                .eq(merchantId != null, Complaint::getMerchantId, merchantId)
                .ge(start != null, Complaint::getCreateTime, start == null ? null : start.atStartOfDay())
                .lt(end != null, Complaint::getCreateTime, end == null ? null : end.plusDays(1).atStartOfDay());
        return page(wrapper, page, size);
    }

    @Override
    public PageResult<AdminComplaintRow> adminRows(String status, String type, Long merchantId,
                                                   LocalDate start, LocalDate end, String sort,
                                                   int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        LambdaQueryWrapper<Complaint> wrapper = new LambdaQueryWrapper<Complaint>()
                .eq(StringUtils.hasText(status), Complaint::getStatus, status)
                .eq(StringUtils.hasText(type), Complaint::getType, type)
                .eq(merchantId != null, Complaint::getMerchantId, merchantId)
                .ge(start != null, Complaint::getCreateTime, start == null ? null : start.atStartOfDay())
                .lt(end != null, Complaint::getCreateTime, end == null ? null : end.plusDays(1).atStartOfDay());
        if ("urgent".equalsIgnoreCase(sort)) {
            // 即将超时优先：在同一状态组内按到期时间排序，已超时在前
            wrapper.orderByDesc(Complaint::getCreateTime);
            List<Complaint> all = complaintMapper.selectList(wrapper);
            LocalDateTime now = LocalDateTime.now();
            all.sort((left, right) -> {
                int rankCompare = Integer.compare(urgencyRank(left, now), urgencyRank(right, now));
                if (rankCompare != 0) {
                    return rankCompare;
                }
                LocalDateTime leftDeadline = effectiveDeadline(left);
                LocalDateTime rightDeadline = effectiveDeadline(right);
                return Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())
                        .compare(leftDeadline, rightDeadline);
            });
            int from = Math.min((pageNo - 1) * pageSize, all.size());
            int to = Math.min(from + pageSize, all.size());
            List<AdminComplaintRow> rows = all.subList(from, to).stream().map(this::toAdminRow).toList();
            return PageResult.of(rows, all.size(), pageNo, pageSize);
        }
        wrapper.orderByDesc(Complaint::getCreateTime);
        Page<Complaint> result = complaintMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AdminComplaintRow> rows = result.getRecords().stream().map(this::toAdminRow).toList();
        return PageResult.of(rows, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public AdminComplaintStats adminStats(String type, Long merchantId, LocalDate start, LocalDate end) {
        List<Complaint> all = complaintMapper.selectList(new LambdaQueryWrapper<Complaint>()
                .eq(StringUtils.hasText(type), Complaint::getType, type)
                .eq(merchantId != null, Complaint::getMerchantId, merchantId)
                .ge(start != null, Complaint::getCreateTime, start == null ? null : start.atStartOfDay())
                .lt(end != null, Complaint::getCreateTime, end == null ? null : end.plusDays(1).atStartOfDay())
                .select(Complaint::getId, Complaint::getStatus, Complaint::getAcceptDeadline,
                        Complaint::getHandleDeadline));
        LocalDateTime now = LocalDateTime.now();
        long waitAccept = 0, processing = 0, waitConfirm = 0, closed = 0;
        long acceptOverdue = 0, handleOverdue = 0, dueSoon = 0;
        for (Complaint complaint : all) {
            String status = complaint.getStatus();
            if (ComplaintConstants.WAIT_ACCEPT.equals(status)) {
                waitAccept++;
                if (complaint.getAcceptDeadline() != null && complaint.getAcceptDeadline().isBefore(now)) {
                    acceptOverdue++;
                }
            } else if (ComplaintConstants.PROCESSING.equals(status)) {
                processing++;
                if (complaint.getHandleDeadline() != null && complaint.getHandleDeadline().isBefore(now)) {
                    handleOverdue++;
                }
            } else if (ComplaintConstants.WAIT_CONFIRM.equals(status)) {
                waitConfirm++;
            } else if (ComplaintConstants.CLOSED.equals(status)) {
                closed++;
            }
            if (isDueSoon(complaint, now)) {
                dueSoon++;
            }
        }
        return new AdminComplaintStats(all.size(), waitAccept, processing, waitConfirm, closed,
                acceptOverdue, handleOverdue, dueSoon);
    }

    @Override
    public Long adminAccountId(Long complaintId) {
        return requireById(complaintId).getAccountId();
    }

    @Override
    public Map<Long, Long> countByAccountIds(java.util.Collection<Long> accountIds) {
        Map<Long, Long> counts = new HashMap<>();
        if (accountIds == null || accountIds.isEmpty()) {
            return counts;
        }
        List<Long> ids = accountIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return counts;
        }
        for (Complaint complaint : complaintMapper.selectList(new LambdaQueryWrapper<Complaint>()
                .in(Complaint::getAccountId, ids)
                .select(Complaint::getAccountId))) {
            counts.merge(complaint.getAccountId(), 1L, Long::sum);
        }
        return counts;
    }

    private AdminComplaintRow toAdminRow(Complaint complaint) {
        LocalDateTime now = LocalDateTime.now();
        boolean acceptOverdue = ComplaintConstants.WAIT_ACCEPT.equals(complaint.getStatus())
                && complaint.getAcceptDeadline() != null && complaint.getAcceptDeadline().isBefore(now);
        boolean handleOverdue = ComplaintConstants.PROCESSING.equals(complaint.getStatus())
                && complaint.getHandleDeadline() != null && complaint.getHandleDeadline().isBefore(now);
        String summary = complaint.getContent() == null ? ""
                : (complaint.getContent().length() <= MAX_SUMMARY_LENGTH
                ? complaint.getContent() : complaint.getContent().substring(0, MAX_SUMMARY_LENGTH));
        return new AdminComplaintRow(
                complaint.getId(), complaint.getComplaintNo(), complaint.getMerchantId(),
                complaint.getAccountId(), complaint.getType(), complaint.getStatus(), summary,
                complaint.getCreateTime(), complaint.getAcceptDeadline(), complaint.getHandleDeadline(),
                acceptOverdue, handleOverdue);
    }

    /**
     * 紧急排序分组：0=已超时，1=6 小时内即将到期，2=其余（含非活跃状态与期限为空）。
     */
    private int urgencyRank(Complaint complaint, LocalDateTime now) {
        LocalDateTime deadline = effectiveDeadline(complaint);
        if (deadline == null) {
            return 2;
        }
        if (deadline.isBefore(now)) {
            return 0;
        }
        if (deadline.isBefore(now.plusHours(DUE_SOON_HOURS))) {
            return 1;
        }
        return 2;
    }

    private LocalDateTime effectiveDeadline(Complaint complaint) {
        if (ComplaintConstants.WAIT_ACCEPT.equals(complaint.getStatus())) {
            return complaint.getAcceptDeadline();
        }
        if (ComplaintConstants.PROCESSING.equals(complaint.getStatus())) {
            return complaint.getHandleDeadline();
        }
        return null;
    }

    private boolean isDueSoon(Complaint complaint, LocalDateTime now) {
        LocalDateTime deadline = effectiveDeadline(complaint);
        return deadline != null && !deadline.isBefore(now)
                && deadline.isBefore(now.plusHours(DUE_SOON_HOURS));
    }

    @Override
    public ComplaintDetailView adminDetail(Long complaintId) {
        return buildDetail(requireById(complaintId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long adminId, Long complaintId) {
        Complaint complaint = requireById(complaintId);
        if (!ComplaintConstants.WAIT_ACCEPT.equals(complaint.getStatus())) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "只有待受理的投诉可以受理");
        }
        transition(complaint, ComplaintConstants.WAIT_ACCEPT, ComplaintConstants.PROCESSING,
                ComplaintConstants.ACTION_ACCEPT, ComplaintConstants.OPERATOR_ADMIN, adminId, "管理员受理",
                wrapper -> wrapper
                        .set(Complaint::getAcceptTime, LocalDateTime.now())
                        .set(Complaint::getAcceptorId, adminId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long adminId, Long complaintId, ComplaintHandleRequest request) {
        Complaint complaint = requireById(complaintId);
        if (!ComplaintConstants.PROCESSING.equals(complaint.getStatus())) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "只有处理中的投诉可以提交结果");
        }
        String responsibility = request.responsibility().trim().toUpperCase();
        String measure = request.measure().trim().toUpperCase();
        // 服务端枚举校验（前端同时保留下拉限制，历史数据不受影响）
        if (!Set.of(ComplaintConstants.RESP_MERCHANT, ComplaintConstants.RESP_USER,
                ComplaintConstants.RESP_BOTH, ComplaintConstants.RESP_UNKNOWN).contains(responsibility)) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "责任认定只能是 MERCHANT / USER / BOTH / UNKNOWN");
        }
        if (!Set.of(ComplaintConstants.MEASURE_NONE, ComplaintConstants.MEASURE_WARNING,
                ComplaintConstants.MEASURE_RECTIFY, ComplaintConstants.MEASURE_DISABLE).contains(measure)) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "处理措施只能是 NONE / WARNING / RECTIFY / DISABLE");
        }
        LocalDateTime now = LocalDateTime.now();
        transition(complaint, ComplaintConstants.PROCESSING, ComplaintConstants.WAIT_CONFIRM,
                ComplaintConstants.ACTION_HANDLE, ComplaintConstants.OPERATOR_ADMIN, adminId,
                request.handleOpinion(),
                wrapper -> wrapper
                        .set(Complaint::getResponsibility, responsibility)
                        .set(Complaint::getMeasure, measure)
                        .set(Complaint::getHandleOpinion, request.handleOpinion())
                        .set(Complaint::getHandleTime, now)
                        .set(Complaint::getHandlerId, adminId)
                        .set(Complaint::getAppealDeadline, now.plusDays(ComplaintConstants.APPEAL_DAYS)));

        if (ComplaintConstants.MEASURE_DISABLE.equals(measure) && complaint.getMerchantId() != null) {
            shopProfileService.disableByAdmin(complaint.getMerchantId(), "投诉处理措施：停用");
        }
        if (ComplaintConstants.MEASURE_RECTIFY.equals(measure) && complaint.getMerchantId() != null) {
            // 5.6.4 联动：措施为整改时同事务生成整改任务
            inspectionService.createRectificationFromComplaint(
                    complaint.getMerchantId(), complaintId, request.handleOpinion(),
                    now.plusDays(7));
        }
        notifyService.writeInApp(complaint.getAccountId(), Role.USER, NotifyConstants.MSG_COMPLAINT,
                "投诉处理结果", "您的投诉已处理：" + request.handleOpinion(),
                NotifyConstants.BIZ_COMPLAINT, complaintId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewAppeal(Long adminId, Long complaintId, String opinion) {
        Complaint complaint = requireById(complaintId);
        if (complaint.getAppealCount() == null || complaint.getAppealCount() == 0) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "该投诉没有申诉记录");
        }
        transition(complaint, ComplaintConstants.PROCESSING, ComplaintConstants.CLOSED,
                ComplaintConstants.ACTION_APPEAL_REVIEW, ComplaintConstants.OPERATOR_ADMIN, adminId,
                StringUtils.hasText(opinion) ? opinion : "申诉复核完成，结论为最终结论",
                wrapper -> wrapper
                        .set(Complaint::getCloseTime, LocalDateTime.now())
                        .set(Complaint::getCloseType, ComplaintConstants.CLOSE_ADMIN));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoCloseExpired() {
        LocalDateTime threshold = LocalDateTime.now().minusDays(ComplaintConstants.AUTO_CLOSE_DAYS);
        List<Complaint> expired = complaintMapper.selectList(new LambdaQueryWrapper<Complaint>()
                .eq(Complaint::getStatus, ComplaintConstants.WAIT_CONFIRM)
                .isNotNull(Complaint::getHandleTime)
                .lt(Complaint::getHandleTime, threshold)
                .last("limit 100"));
        int closed = 0;
        for (Complaint complaint : expired) {
            try {
                transition(complaint, ComplaintConstants.WAIT_CONFIRM, ComplaintConstants.CLOSED,
                        ComplaintConstants.ACTION_AUTO_CLOSE, ComplaintConstants.OPERATOR_SYSTEM, null,
                        "7 天未确认，系统自动关闭",
                        wrapper -> wrapper
                                .set(Complaint::getCloseTime, LocalDateTime.now())
                                .set(Complaint::getCloseType, ComplaintConstants.CLOSE_AUTO));
                closed++;
            } catch (Exception e) {
                log.warn("自动关闭投诉失败 complaintId={}", complaint.getId(), e);
            }
        }
        return closed;
    }

    // ===================== 内部方法 =====================

    private List<String> parseImages(String imagesJson) {
        if (!StringUtils.hasText(imagesJson)) {
            return List.of();
        }
        try {
            return JsonUtils.mapper().readValue(imagesJson, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("解析投诉图片失败 json={}", imagesJson);
            return List.of();
        }
    }

    private Complaint requireById(Long complaintId) {
        Complaint complaint = complaintMapper.selectById(complaintId);
        if (complaint == null) {
            throw new BizException(ErrorCode.COMPLAINT_NOT_FOUND);
        }
        return complaint;
    }

    private Complaint requireByAccount(Long accountId, Long complaintId) {
        Complaint complaint = requireById(complaintId);
        if (!complaint.getAccountId().equals(accountId)) {
            throw new BizException(ErrorCode.COMPLAINT_NOT_FOUND);
        }
        return complaint;
    }

    private Complaint requireByMerchant(Long merchantId, Long complaintId) {
        Complaint complaint = requireById(complaintId);
        if (complaint.getMerchantId() == null || !complaint.getMerchantId().equals(merchantId)) {
            throw new BizException(ErrorCode.COMPLAINT_NOT_FOUND);
        }
        return complaint;
    }

    private String normalizeSource(String source) {
        if (!StringUtils.hasText(source)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "投诉入口不能为空");
        }
        String value = source.trim().toUpperCase();
        if (!ComplaintConstants.SOURCE_ORDER.equals(value)
                && !ComplaintConstants.SOURCE_MERCHANT.equals(value)
                && !ComplaintConstants.SOURCE_FEEDBACK.equals(value)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "投诉入口只能是 ORDER / MERCHANT / FEEDBACK");
        }
        return value;
    }

    /**
     * 条件更新状态并写流水。
     */
    private void transition(Complaint complaint, String from, String to, String action,
                            String operatorType, Long operatorId, String content,
                            Consumer<LambdaUpdateWrapper<Complaint>> extraSets) {
        LambdaUpdateWrapper<Complaint> wrapper = new LambdaUpdateWrapper<Complaint>()
                .eq(Complaint::getId, complaint.getId())
                .eq(Complaint::getStatus, from)
                .set(Complaint::getStatus, to)
                .setSql("version = version + 1, update_time = now(3)");
        if (extraSets != null) {
            extraSets.accept(wrapper);
        }
        if (complaintMapper.update(null, wrapper) == 0) {
            throw new BizException(ErrorCode.COMPLAINT_STATUS_ILLEGAL, "投诉状态已变化，请刷新");
        }
        writeProcess(complaint, action, operatorType, operatorId, content, from, to);
    }

    private void writeProcess(Complaint complaint, String action, String operatorType, Long operatorId,
                              String content, String fromStatus, String toStatus) {
        ComplaintProcess process = new ComplaintProcess();
        process.setComplaintId(complaint.getId());
        process.setAction(action);
        process.setOperatorType(operatorType);
        process.setOperatorId(operatorId);
        process.setContent(content);
        process.setFromStatus(fromStatus);
        process.setToStatus(toStatus);
        complaintProcessMapper.insert(process);
    }

    private PageResult<ComplaintCardView> page(LambdaQueryWrapper<Complaint> wrapper, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        wrapper.orderByDesc(Complaint::getCreateTime);
        Page<Complaint> result = complaintMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<ComplaintCardView> cards = result.getRecords().stream().map(this::toCard).toList();
        return PageResult.of(cards, result.getTotal(), pageNo, pageSize);
    }

    private ComplaintCardView toCard(Complaint complaint) {
        LocalDateTime now = LocalDateTime.now();
        boolean acceptOverdue = ComplaintConstants.WAIT_ACCEPT.equals(complaint.getStatus())
                && complaint.getAcceptDeadline() != null && complaint.getAcceptDeadline().isBefore(now);
        boolean handleOverdue = ComplaintConstants.PROCESSING.equals(complaint.getStatus())
                && complaint.getHandleDeadline() != null && complaint.getHandleDeadline().isBefore(now);
        String summary = complaint.getContent() == null ? ""
                : (complaint.getContent().length() <= MAX_SUMMARY_LENGTH
                ? complaint.getContent() : complaint.getContent().substring(0, MAX_SUMMARY_LENGTH));
        return new ComplaintCardView(
                complaint.getId(),
                complaint.getComplaintNo(),
                complaint.getMerchantId(),
                complaint.getType(),
                complaint.getStatus(),
                summary,
                complaint.getCreateTime(),
                complaint.getAcceptDeadline(),
                complaint.getHandleDeadline(),
                acceptOverdue,
                handleOverdue);
    }

    private ComplaintDetailView buildDetail(Complaint complaint) {        List<ComplaintProcess> processes = complaintProcessMapper.selectList(
                new LambdaQueryWrapper<ComplaintProcess>()
                        .eq(ComplaintProcess::getComplaintId, complaint.getId())
                        .orderByAsc(ComplaintProcess::getCreateTime));
        List<String> images = parseImages(complaint.getImages());
        return new ComplaintDetailView(
                complaint.getId(),
                complaint.getComplaintNo(),
                complaint.getMerchantId(),
                complaint.getOrderId(),
                complaint.getSource(),
                complaint.getType(),
                complaint.getContent(),
                images,
                complaint.getContactPhone(),
                complaint.getStatus(),
                complaint.getAcceptDeadline(),
                complaint.getHandleDeadline(),
                complaint.getAcceptTime(),
                complaint.getResponsibility(),
                complaint.getMeasure(),
                complaint.getHandleOpinion(),
                complaint.getHandleTime(),
                Integer.valueOf(1).equals(complaint.getUpgraded()),
                complaint.getReopenCount() == null ? 0 : complaint.getReopenCount(),
                complaint.getAppealCount() == null ? 0 : complaint.getAppealCount(),
                complaint.getAppealDeadline(),
                complaint.getUserConfirmTime(),
                complaint.getCloseTime(),
                complaint.getCloseType(),
                complaint.getCreateTime(),
                processes.stream()
                        .map(item -> new ComplaintDetailView.ProcessView(
                                item.getAction(), item.getOperatorType(), item.getContent(),
                                item.getFromStatus(), item.getToStatus(), item.getCreateTime()))
                        .toList());
    }
}
