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
import team1.merchant.content.dto.TaskCardView;
import team1.merchant.content.dto.TaskDetailView;
import team1.merchant.content.dto.TaskPublishRequest;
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

        taskReceiverMapper.update(null, new LambdaUpdateWrapper<TaskReceiver>()
                .eq(TaskReceiver::getId, receiver.getId())
                .set(TaskReceiver::getStatus, ContentConstants.RECEIVER_SUBMITTED)
                .set(TaskReceiver::getSubmitCount, submitNo)
                .set(TaskReceiver::getLastSubmitTime, LocalDateTime.now())
                .setSql("version = version + 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long adminId, Long taskId, Long receiverId, boolean pass, String opinion) {
        TaskReceiver receiver = taskReceiverMapper.selectById(receiverId);
        if (receiver == null || !receiver.getTaskId().equals(taskId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务接收记录不存在");
        }
        TaskSubmission latest = taskSubmissionMapper.selectOne(
                new LambdaQueryWrapper<TaskSubmission>()
                        .eq(TaskSubmission::getReceiverId, receiverId)
                        .orderByDesc(TaskSubmission::getSubmitTime)
                        .last("limit 1"));
        if (latest == null) {
            throw new BizException(ErrorCode.RECTIFICATION_NOT_SUBMITTED, "商家尚未提交");
        }
        if (!pass && !StringUtils.hasText(opinion)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "驳回必须填写意见");
        }
        LocalDateTime now = LocalDateTime.now();
        taskSubmissionMapper.update(null, new LambdaUpdateWrapper<TaskSubmission>()
                .eq(TaskSubmission::getId, latest.getId())
                .set(TaskSubmission::getReviewResult,
                        pass ? ContentConstants.REVIEW_PASS : ContentConstants.REVIEW_REJECT)
                .set(TaskSubmission::getReviewerId, adminId)
                .set(TaskSubmission::getReviewOpinion, opinion)
                .set(TaskSubmission::getReviewTime, now));

        taskReceiverMapper.update(null, new LambdaUpdateWrapper<TaskReceiver>()
                .eq(TaskReceiver::getId, receiverId)
                .set(TaskReceiver::getStatus,
                        pass ? ContentConstants.RECEIVER_APPROVED : ContentConstants.RECEIVER_REJECTED)
                .set(TaskReceiver::getReviewerId, adminId)
                .set(TaskReceiver::getReviewTime, now)
                .setSql("version = version + 1"));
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
        List<TaskReceiverView> views = result.getRecords().stream()
                .map(receiver -> new TaskReceiverView(
                        receiver.getId(),
                        receiver.getMerchantId(),
                        receiver.getStatus(),
                        receiver.getSubmitCount() == null ? 0 : receiver.getSubmitCount(),
                        receiver.getLastSubmitTime(),
                        Integer.valueOf(1).equals(receiver.getOverdue()),
                        receiver.getReviewerId(),
                        receiver.getReviewTime()))
                .toList();
        return PageResult.of(views, result.getTotal(), pageNo, pageSize);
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
