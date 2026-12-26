package team1.merchant.content.service.impl;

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
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.Role;
import team1.merchant.common.util.JsonUtils;
import team1.merchant.content.dto.AdminTaskRow;
import team1.merchant.content.dto.TaskCardView;
import team1.merchant.content.dto.TaskDetailView;
import team1.merchant.content.dto.TaskPublishRequest;
import team1.merchant.content.dto.TaskReceiverDetailView;
import team1.merchant.content.dto.TaskReceiverView;
import team1.merchant.content.dto.TaskSubmitRequest;
import team1.merchant.content.entity.Task;
import team1.merchant.content.entity.TaskReceiver;
import team1.merchant.content.entity.TaskSubmission;
import team1.merchant.content.enums.ContentConstants;
import team1.merchant.content.mapper.TaskMapper;
import team1.merchant.content.mapper.TaskReceiverMapper;
import team1.merchant.content.mapper.TaskSubmissionMapper;
import team1.merchant.content.service.TaskService;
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
 * 任务服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final TaskMapper taskMapper;
    private final TaskReceiverMapper taskReceiverMapper;
    private final TaskSubmissionMapper taskSubmissionMapper;
    private final ShopProfileService shopProfileService;
    private final NotifyService notifyService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publish(Long publisherId, TaskPublishRequest request) {
        validatePublishRequest(request);
        List<Long> merchantIds = resolveScope(request.scopeType(), request.scopeValue());

        Task task = new Task();
        task.setTitle(request.title().trim());
        task.setRequirement(request.requirement());
        task.setMaterialType(request.materialType().trim().toUpperCase());
        task.setScopeType(request.scopeType().trim().toUpperCase());
        task.setScopeValue(request.scopeValue() == null || request.scopeValue().isEmpty()
                ? null : JsonUtils.toJson(request.scopeValue()));
        task.setDeadline(request.deadline());
        task.setStatus(ContentConstants.TASK_PUBLISHED);
        task.setPublishTime(LocalDateTime.now());
        task.setPublisherId(publisherId);
        taskMapper.insert(task);

        for (Long merchantId : merchantIds) {
            TaskReceiver receiver = new TaskReceiver();
            receiver.setTaskId(task.getId());
            receiver.setMerchantId(merchantId);
            receiver.setStatus(ContentConstants.RECEIVER_WAIT);
            receiver.setSubmitCount(0);
            receiver.setOverdue(0);
            taskReceiverMapper.insert(receiver);

            MerchantProfile profile = shopProfileService.requireByMerchantId(merchantId);
            notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                    NotifyConstants.MSG_TASK, "新任务：" + task.getTitle(),
                    "请在 " + task.getDeadline() + " 前提交材料",
                    NotifyConstants.BIZ_TASK, task.getId());
        }
        log.info("任务下发 taskId={} 商家数={}", task.getId(), merchantIds.size());
        return task.getId();
    }

    @Override
    public PageResult<TaskCardView> merchantList(Long merchantId, String status, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<TaskReceiver> receiverPage = taskReceiverMapper.selectPage(
                new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<TaskReceiver>()
                        .eq(TaskReceiver::getMerchantId, merchantId)
                        .eq(StringUtils.hasText(status), TaskReceiver::getStatus, status)
                        .orderByDesc(TaskReceiver::getCreateTime));
        List<TaskReceiver> receivers = receiverPage.getRecords();
        if (receivers.isEmpty()) {
            return PageResult.empty(pageNo, pageSize);
        }
        List<Long> ids = receivers.stream().map(TaskReceiver::getTaskId).distinct().toList();
        Map<Long, Task> taskMap = new LinkedHashMap<>();
        for (Task task : taskMapper.selectList(new LambdaQueryWrapper<Task>().in(Task::getId, ids))) {
            taskMap.put(task.getId(), task);
        }
        List<TaskCardView> cards = new ArrayList<>();
        for (TaskReceiver receiver : receivers) {
            Task task = taskMap.get(receiver.getTaskId());
            if (task == null || ContentConstants.TASK_CLOSED.equals(task.getStatus())) {
                continue;
            }
            cards.add(new TaskCardView(
                    task.getId(),
                    task.getTitle(),
                    task.getRequirement(),
                    task.getDeadline(),
                    receiver.getStatus(),
                    Integer.valueOf(1).equals(receiver.getOverdue())));
        }
        return PageResult.of(cards, receiverPage.getTotal(), pageNo, pageSize);
    }

    @Override
    public TaskDetailView merchantDetail(Long merchantId, Long taskId) {
        TaskReceiver receiver = requireReceiver(merchantId, taskId);
        Task task = requireTask(taskId);
        List<TaskSubmission> submissions = taskSubmissionMapper.selectList(
                new LambdaQueryWrapper<TaskSubmission>()
                        .eq(TaskSubmission::getReceiverId, receiver.getId())
                        .orderByAsc(TaskSubmission::getSubmitTime));
        return new TaskDetailView(
                task.getId(),
                task.getTitle(),
                task.getRequirement(),
                task.getMaterialType(),
                task.getDeadline(),
                receiver.getStatus(),
                Integer.valueOf(1).equals(receiver.getOverdue()),
                receiver.getSubmitCount() == null ? 0 : receiver.getSubmitCount(),
                receiver.getLastSubmitTime(),
                submissions.stream()
                        .map(item -> new TaskDetailView.SubmissionView(
                                item.getSubmitNo(),
                                item.getContent(),
                                parseFileIds(item.getFileIds()),
                                item.getSubmitTime(),
                                item.getReviewResult(),
                                item.getReviewOpinion(),
                                item.getReviewTime()))
                        .toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long merchantId, Long taskId, TaskSubmitRequest request) {
        TaskReceiver receiver = requireReceiver(merchantId, taskId);
        Task task = requireTask(taskId);
        if (!ContentConstants.TASK_PUBLISHED.equals(task.getStatus())) {
            throw new BizException(ErrorCode.TASK_CLOSED);
        }
        if (task.getDeadline() != null && task.getDeadline().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.TASK_DEADLINE_PASSED);
        }
        // 商家提交状态限制：WAIT_SUBMIT / REJECTED 可提交；SUBMITTED 审核中不可覆盖；APPROVED 已通过不可再提交
        if (!ContentConstants.RECEIVER_WAIT.equals(receiver.getStatus())
                && !ContentConstants.RECEIVER_REJECTED.equals(receiver.getStatus())) {
            throw new BizException(ErrorCode.TASK_SUBMIT_NOT_ALLOWED);
        }
        if (!StringUtils.hasText(request.content())
                && (request.fileIds() == null || request.fileIds().isEmpty())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写文字材料或上传文件");
        }

        int submitNo = (receiver.getSubmitCount() == null ? 0 : receiver.getSubmitCount()) + 1;
        TaskSubmission submission = new TaskSubmission();
        submission.setTaskId(taskId);
        submission.setReceiverId(receiver.getId());
        submission.setMerchantId(merchantId);
        submission.setSubmitNo(submitNo);
        submission.setContent(request.content());
        submission.setFileIds(request.fileIds() == null || request.fileIds().isEmpty()
                ? null : JsonUtils.toJson(request.fileIds()));
        submission.setSubmitTime(LocalDateTime.now());
        taskSubmissionMapper.insert(submission);

        // 条件更新：只有仍处于 WAIT_SUBMIT / REJECTED 时才能提交，避免并发绕过状态限制
        int rows = taskReceiverMapper.update(null, new LambdaUpdateWrapper<TaskReceiver>()
                .eq(TaskReceiver::getId, receiver.getId())
                .in(TaskReceiver::getStatus,
                        ContentConstants.RECEIVER_WAIT, ContentConstants.RECEIVER_REJECTED)
                .set(TaskReceiver::getStatus, ContentConstants.RECEIVER_SUBMITTED)
                .set(TaskReceiver::getSubmitCount, submitNo)
                .set(TaskReceiver::getLastSubmitTime, LocalDateTime.now())
                .setSql("version = version + 1"));
        if (rows == 0) {
            throw new BizException(ErrorCode.TASK_SUBMIT_NOT_ALLOWED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long adminId, Long taskId, Long receiverId, boolean pass, String opinion) {
        Task task = requireTask(taskId);
        if (!ContentConstants.TASK_PUBLISHED.equals(task.getStatus())
                && !ContentConstants.TASK_CLOSED.equals(task.getStatus())) {
            throw new BizException(ErrorCode.TASK_REVIEW_NOT_ALLOWED);
        }
        TaskReceiver receiver = taskReceiverMapper.selectById(receiverId);
        if (receiver == null || !receiver.getTaskId().equals(taskId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务接收记录不存在");
        }
        if (!ContentConstants.RECEIVER_SUBMITTED.equals(receiver.getStatus())) {
            throw new BizException(ErrorCode.TASK_REVIEW_NOT_ALLOWED);
        }
        TaskSubmission latest = latestSubmission(receiverId);
        if (latest == null) {
            throw new BizException(ErrorCode.RECTIFICATION_NOT_SUBMITTED, "商家尚未提交");
        }
        if (latest.getReviewResult() != null) {
            throw new BizException(ErrorCode.TASK_REVIEW_NOT_ALLOWED, "该提交已审核，不能重复审核");
        }
        if (!pass && !StringUtils.hasText(opinion)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "驳回必须填写意见");
        }
        LocalDateTime now = LocalDateTime.now();
        int submissionRows = taskSubmissionMapper.update(null, new LambdaUpdateWrapper<TaskSubmission>()
                .eq(TaskSubmission::getId, latest.getId())
                .isNull(TaskSubmission::getReviewResult)
                .set(TaskSubmission::getReviewResult,
                        pass ? ContentConstants.REVIEW_PASS : ContentConstants.REVIEW_REJECT)
                .set(TaskSubmission::getReviewerId, adminId)
                .set(TaskSubmission::getReviewOpinion, opinion)
                .set(TaskSubmission::getReviewTime, now));
        if (submissionRows == 0) {
            throw new BizException(ErrorCode.TASK_REVIEW_NOT_ALLOWED, "该提交已审核或状态已变化，请刷新");
        }

        int receiverRows = taskReceiverMapper.update(null, new LambdaUpdateWrapper<TaskReceiver>()
                .eq(TaskReceiver::getId, receiverId)
                .eq(TaskReceiver::getStatus, ContentConstants.RECEIVER_SUBMITTED)
                .set(TaskReceiver::getStatus,
                        pass ? ContentConstants.RECEIVER_APPROVED : ContentConstants.RECEIVER_REJECTED)
                .set(TaskReceiver::getReviewerId, adminId)
                .set(TaskReceiver::getReviewTime, now)
                .setSql("version = version + 1"));
        if (receiverRows == 0) {
            throw new BizException(ErrorCode.TASK_REVIEW_NOT_ALLOWED, "接收记录状态已变化，请刷新");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markOverdue() {
        List<Task> expiredTasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getStatus, ContentConstants.TASK_PUBLISHED)
                .lt(Task::getDeadline, LocalDateTime.now())
                .last("limit 100"));
        int marked = 0;
        for (Task task : expiredTasks) {
            List<TaskReceiver> pending = taskReceiverMapper.selectList(
                    new LambdaQueryWrapper<TaskReceiver>()
                            .eq(TaskReceiver::getTaskId, task.getId())
                            .eq(TaskReceiver::getStatus, ContentConstants.RECEIVER_WAIT)
                            .eq(TaskReceiver::getOverdue, 0));
            for (TaskReceiver receiver : pending) {
                LocalDateTime now = LocalDateTime.now();
                int rows = taskReceiverMapper.update(null, new LambdaUpdateWrapper<TaskReceiver>()
                        .eq(TaskReceiver::getId, receiver.getId())
                        .eq(TaskReceiver::getOverdue, 0)
                        .set(TaskReceiver::getOverdue, 1)
                        .set(TaskReceiver::getOverdueTime, now));
                if (rows == 0) {
                    continue;
                }
                marked++;
                MerchantProfile profile = shopProfileService.requireByMerchantId(receiver.getMerchantId());
                notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                        NotifyConstants.MSG_TASK_OVERDUE, "任务已逾期：" + task.getTitle(),
                        "请尽快提交材料", NotifyConstants.BIZ_TASK, task.getId());
            }
        }
        return marked;
    }

    @Override
    public PageResult<TaskReceiverView> taskReceivers(Long taskId, int page, int size) {
        requireTask(taskId);
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<TaskReceiver> result = taskReceiverMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<TaskReceiver>()
                        .eq(TaskReceiver::getTaskId, taskId)
                        .orderByAsc(TaskReceiver::getMerchantId));
        List<Long> receiverIds = result.getRecords().stream().map(TaskReceiver::getId).toList();
        Map<Long, TaskReceiverView.SubmissionView> latestByReceiver = latestSubmissions(receiverIds);
        List<TaskReceiverView> views = result.getRecords().stream()
                .map(receiver -> new TaskReceiverView(
                        receiver.getId(),
                        receiver.getMerchantId(),
                        null,
                        receiver.getStatus(),
                        receiver.getSubmitCount() == null ? 0 : receiver.getSubmitCount(),
                        receiver.getLastSubmitTime(),
                        Integer.valueOf(1).equals(receiver.getOverdue()),
                        receiver.getReviewerId(),
                        receiver.getReviewTime(),
                        latestByReceiver.get(receiver.getId())))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
    }

    // ===================== 管理端 =====================

    @Override
    public PageResult<AdminTaskRow> adminList(String status, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<Task> result = taskMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<Task>()
                        .eq(StringUtils.hasText(status), Task::getStatus, status)
                        .orderByDesc(Task::getCreateTime));
        List<Task> tasks = result.getRecords();
        Map<Long, long[]> statsByTask = receiverStatsForTasks(
                tasks.stream().map(Task::getId).toList());
        List<AdminTaskRow> rows = tasks.stream()
                .map(task -> toAdminRow(task,
                        statsByTask.getOrDefault(task.getId(), new long[]{0, 0, 0, 0, 0, 0, 0})))
                .toList();
        return PageResult.of(rows, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public AdminTaskRow adminDetail(Long taskId) {
        Task task = requireTask(taskId);
        return toAdminRow(task, receiverStatsForTasks(List.of(taskId))
                .getOrDefault(taskId, new long[]{0, 0, 0, 0, 0, 0, 0}));
    }

    @Override
    public TaskReceiverDetailView receiverDetail(Long taskId, Long receiverId) {
        Task task = requireTask(taskId);
        TaskReceiver receiver = taskReceiverMapper.selectById(receiverId);
        if (receiver == null || !receiver.getTaskId().equals(taskId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务接收记录不存在");
        }
        List<TaskReceiverView.SubmissionView> submissions = taskSubmissionMapper.selectList(
                        new LambdaQueryWrapper<TaskSubmission>()
                                .eq(TaskSubmission::getReceiverId, receiverId)
                                .orderByAsc(TaskSubmission::getSubmitTime)
                                .orderByAsc(TaskSubmission::getSubmitNo)
                                .orderByAsc(TaskSubmission::getId))
                .stream().map(this::toSubmissionView).toList();
        return new TaskReceiverDetailView(
                task.getId(), task.getTitle(), task.getRequirement(), task.getMaterialType(),
                task.getDeadline(), task.getStatus(),
                receiver.getId(), receiver.getMerchantId(), null,
                receiver.getStatus(), receiver.getSubmitCount() == null ? 0 : receiver.getSubmitCount(),
                receiver.getLastSubmitTime(), Integer.valueOf(1).equals(receiver.getOverdue()),
                receiver.getReviewerId(), receiver.getReviewTime(),
                submissions);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int remind(Long taskId) {
        Task task = requireTask(taskId);
        if (ContentConstants.TASK_CLOSED.equals(task.getStatus())) {
            throw new BizException(ErrorCode.TASK_CLOSED);
        }
        // 只催办 WAIT_SUBMIT（含已逾期未提交）；已提交/已通过/已驳回不再催办
        List<TaskReceiver> pending = taskReceiverMapper.selectList(new LambdaQueryWrapper<TaskReceiver>()
                .eq(TaskReceiver::getTaskId, taskId)
                .eq(TaskReceiver::getStatus, ContentConstants.RECEIVER_WAIT));
        int sent = 0;
        for (TaskReceiver receiver : pending) {
            MerchantProfile profile = shopProfileService.requireByMerchantId(receiver.getMerchantId());
            notifyService.writeInApp(profile.getAccountId(), Role.MERCHANT,
                    NotifyConstants.MSG_TASK, "任务催办：" + task.getTitle(),
                    "请尽快提交任务材料，截止时间 " + task.getDeadline(),
                    NotifyConstants.BIZ_TASK, taskId);
            sent++;
        }
        log.info("任务催办 taskId={} 发送条数={}", taskId, sent);
        return sent;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long taskId) {
        requireTask(taskId);
        taskMapper.update(null, new LambdaUpdateWrapper<Task>()
                .eq(Task::getId, taskId)
                .ne(Task::getStatus, ContentConstants.TASK_CLOSED)
                .set(Task::getStatus, ContentConstants.TASK_CLOSED));
    }

    // ===================== 内部方法 =====================

    /**
     * 统一的最新提交排序：submit_time DESC, submit_no DESC, id DESC。
     * 管理端审核、接收列表、接收详情都必须与这里保持同一口径。
     */
    private TaskSubmission latestSubmission(Long receiverId) {
        return taskSubmissionMapper.selectOne(new LambdaQueryWrapper<TaskSubmission>()
                .eq(TaskSubmission::getReceiverId, receiverId)
                .orderByDesc(TaskSubmission::getSubmitTime)
                .orderByDesc(TaskSubmission::getSubmitNo)
                .orderByDesc(TaskSubmission::getId)
                .last("limit 1"));
    }

    /**
     * 按当前页接收记录批量取最新提交，避免 N+1。
     */
    private Map<Long, TaskReceiverView.SubmissionView> latestSubmissions(List<Long> receiverIds) {
        Map<Long, TaskReceiverView.SubmissionView> latest = new LinkedHashMap<>();
        if (receiverIds == null || receiverIds.isEmpty()) {
            return latest;
        }
        List<TaskSubmission> submissions = taskSubmissionMapper.selectList(
                new LambdaQueryWrapper<TaskSubmission>()
                        .in(TaskSubmission::getReceiverId, receiverIds)
                        .orderByDesc(TaskSubmission::getSubmitTime)
                        .orderByDesc(TaskSubmission::getSubmitNo)
                        .orderByDesc(TaskSubmission::getId));
        for (TaskSubmission submission : submissions) {
            latest.putIfAbsent(submission.getReceiverId(), toSubmissionView(submission));
        }
        return latest;
    }

    private TaskReceiverView.SubmissionView toSubmissionView(TaskSubmission submission) {
        return new TaskReceiverView.SubmissionView(
                submission.getSubmitNo() == null ? 0 : submission.getSubmitNo(),
                submission.getContent(),
                parseFileIds(submission.getFileIds()),
                submission.getSubmitTime(),
                submission.getReviewResult(),
                submission.getReviewOpinion(),
                submission.getReviewTime());
    }

    /**
     * 按任务批量统计接收状态（一次查询），避免列表逐任务 N+1。
     * wait 含逾期，pendingOverdue 是其中已逾期的部分。
     */
    private Map<Long, long[]> receiverStatsForTasks(List<Long> taskIds) {
        Map<Long, long[]> stats = new LinkedHashMap<>();
        if (taskIds == null || taskIds.isEmpty()) {
            return stats;
        }
        List<TaskReceiver> receivers = taskReceiverMapper.selectList(new LambdaQueryWrapper<TaskReceiver>()
                .in(TaskReceiver::getTaskId, taskIds)
                .select(TaskReceiver::getId, TaskReceiver::getTaskId, TaskReceiver::getStatus,
                        TaskReceiver::getOverdue));
        for (TaskReceiver receiver : receivers) {
            long[] stat = stats.computeIfAbsent(receiver.getTaskId(), key -> new long[7]);
            stat[0]++;
            String status = receiver.getStatus();
            boolean overdue = Integer.valueOf(1).equals(receiver.getOverdue());
            if (ContentConstants.RECEIVER_WAIT.equals(status)) {
                stat[1]++;
                if (overdue) {
                    stat[3]++;
                } else {
                    stat[2]++;
                }
            } else if (ContentConstants.RECEIVER_SUBMITTED.equals(status)) {
                stat[4]++;
            } else if (ContentConstants.RECEIVER_APPROVED.equals(status)) {
                stat[5]++;
            } else if (ContentConstants.RECEIVER_REJECTED.equals(status)) {
                stat[6]++;
            }
        }
        return stats;
    }

    private AdminTaskRow toAdminRow(Task task, long[] stats) {
        return new AdminTaskRow(
                task.getId(), task.getTitle(), task.getRequirement(), task.getMaterialType(),
                task.getScopeType(), parseScopeValue(task.getScopeValue()), task.getDeadline(),
                task.getStatus(), task.getPublishTime(), task.getPublisherId(), task.getCreateTime(),
                stats[0], stats[1], stats[2], stats[3], stats[4], stats[5], stats[6]);
    }

    private List<String> parseScopeValue(String json) {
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

    private void validatePublishRequest(TaskPublishRequest request) {
        if (request.deadline() == null || !request.deadline().isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "截止时间必须晚于当前时间");
        }
        if (!StringUtils.hasText(request.materialType())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "材料类型不能为空");
        }
        String[] parts = request.materialType().split(",");
        boolean any = false;
        for (String part : parts) {
            String value = part.trim().toUpperCase();
            if (value.isEmpty()) {
                continue;
            }
            if (!ContentConstants.MATERIAL_TEXT.equals(value)
                    && !ContentConstants.MATERIAL_IMAGE.equals(value)
                    && !ContentConstants.MATERIAL_FILE.equals(value)) {
                throw new BizException(ErrorCode.PARAM_INVALID,
                        "材料类型只能是 TEXT / IMAGE / FILE: " + part.trim());
            }
            any = true;
        }
        if (!any) {
            throw new BizException(ErrorCode.PARAM_INVALID, "材料类型至少选择一项");
        }
    }

    private Task requireTask(Long taskId) {
        Task task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务不存在");
        }
        return task;
    }

    private TaskReceiver requireReceiver(Long merchantId, Long taskId) {
        TaskReceiver receiver = taskReceiverMapper.selectOne(new LambdaQueryWrapper<TaskReceiver>()
                .eq(TaskReceiver::getTaskId, taskId)
                .eq(TaskReceiver::getMerchantId, merchantId)
                .last("limit 1"));
        if (receiver == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务不存在");
        }
        return receiver;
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

    private List<String> parseFileIds(String json) {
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
