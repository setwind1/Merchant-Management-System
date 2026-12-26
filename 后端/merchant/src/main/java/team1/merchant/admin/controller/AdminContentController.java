package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.dto.AdminAnnouncementView;
import team1.merchant.admin.dto.AdminTaskReceiverView;
import team1.merchant.admin.dto.AdminTaskView;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.admin.service.AdminNameService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.content.dto.AdminAnnouncementReceiverView;
import team1.merchant.content.dto.AdminAnnouncementRow;
import team1.merchant.content.dto.AdminTaskRow;
import team1.merchant.content.dto.AnnouncementPublishRequest;
import team1.merchant.content.dto.TaskPublishRequest;
import team1.merchant.content.dto.TaskReceiverDetailView;
import team1.merchant.content.dto.TaskReceiverView;
import team1.merchant.content.dto.TaskSubmitRequest;
import team1.merchant.content.service.AnnouncementService;
import team1.merchant.content.service.TaskService;
import team1.merchant.shop.service.ShopProfileService;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端公告与任务接口（5.4）。
 */
@Tag(name = "管理端 · 公告与任务")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminContentController {

    private final AnnouncementService announcementService;
    private final TaskService taskService;
    private final AdminNameService adminNameService;
    private final ShopProfileService shopProfileService;

    @Operation(summary = "发布公告", description = "立即或定时发布；按范围展开接收明细并发站内消息")
    @PostMapping("/announcements")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "PUBLISH", objectType = "ANNOUNCEMENT")
    public Result<Long> publishAnnouncement(@Valid @RequestBody AnnouncementPublishRequest request) {
        Long id = announcementService.publish(CurrentUser.adminId(), request);
        AuditLogContext.objectId(id);
        return Result.ok(id);
    }

    @Operation(summary = "公告列表", description = "按状态、标题关键词筛选；needReceipt=0 时已读统计为 null")
    @GetMapping("/announcements")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<PageResult<AdminAnnouncementView>> announcements(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminAnnouncementRow> rows = announcementService.adminList(status, keyword, page, size);
        Map<Long, String> names = adminNameService.adminNames(rows.getList().stream()
                .map(AdminAnnouncementRow::publisherId).collect(Collectors.toSet()));
        List<AdminAnnouncementView> views = rows.getList().stream()
                .map(row -> AdminAnnouncementView.of(row, names.get(row.publisherId())))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "公告详情", description = "含正文、范围、生命周期时间与已读统计")
    @GetMapping("/announcements/{id}")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<AdminAnnouncementView> announcement(@PathVariable Long id) {
        AdminAnnouncementRow row = announcementService.adminDetail(id);
        Map<Long, String> names = row.publisherId() == null ? Map.of()
                : adminNameService.adminNames(Set.of(row.publisherId()));
        return Result.ok(AdminAnnouncementView.of(row, names.get(row.publisherId())));
    }

    @Operation(summary = "公告已读/未读名单", description = "read=true 已读，read=false 未读，不传为全部；仅 needReceipt=1 有意义")
    @GetMapping("/announcements/{id}/receivers")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<PageResult<AdminAnnouncementReceiverView>> announcementReceivers(
            @PathVariable Long id,
            @RequestParam(required = false) Boolean read,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminAnnouncementReceiverView> rows =
                announcementService.adminReceivers(id, read, page, size);
        Map<Long, String> names = shopProfileService.shopNames(rows.getList().stream()
                .map(AdminAnnouncementReceiverView::merchantId).collect(Collectors.toSet()));
        List<AdminAnnouncementReceiverView> views = rows.getList().stream()
                .map(row -> new AdminAnnouncementReceiverView(row.merchantId(),
                        names.get(row.merchantId()), row.readTime(), row.read()))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "撤回公告", description = "允许撤回 PUBLISHED 与 SCHEDULED；已过期拒绝撤回")
    @PostMapping("/announcements/{id}/withdraw")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "WITHDRAW", objectType = "ANNOUNCEMENT",
            objectIdParam = "id")
    public Result<Void> withdrawAnnouncement(@PathVariable Long id) {
        announcementService.withdraw(CurrentUser.adminId(), id);
        return Result.ok();
    }

    @Operation(summary = "下发任务", description = "增加截止时间与材料要求，逾期自动标记")
    @PostMapping("/tasks")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "PUBLISH", objectType = "TASK")
    public Result<Long> publishTask(@Valid @RequestBody TaskPublishRequest request) {
        Long id = taskService.publish(CurrentUser.adminId(), request);
        AuditLogContext.objectId(id);
        return Result.ok(id);
    }

    @Operation(summary = "任务列表", description = "按状态筛选；含接收与提交统计（待提交包含逾期）")
    @GetMapping("/tasks")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<PageResult<AdminTaskView>> tasks(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminTaskRow> rows = taskService.adminList(status, page, size);
        Map<Long, String> names = adminNameService.adminNames(rows.getList().stream()
                .map(AdminTaskRow::publisherId).collect(Collectors.toSet()));
        List<AdminTaskView> views = rows.getList().stream()
                .map(row -> AdminTaskView.of(row, names.get(row.publisherId())))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "任务详情", description = "含要求说明、接收范围与提交统计")
    @GetMapping("/tasks/{id}")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<AdminTaskView> task(@PathVariable Long id) {
        AdminTaskRow row = taskService.adminDetail(id);
        Map<Long, String> names = row.publisherId() == null ? Map.of()
                : adminNameService.adminNames(Set.of(row.publisherId()));
        return Result.ok(AdminTaskView.of(row, names.get(row.publisherId())));
    }

    @Operation(summary = "一键催办", description = "仅对 WAIT_SUBMIT（含逾期未提交）的接收者发站内消息，返回发送条数")
    @PostMapping("/tasks/{id}/remind")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "UPDATE", objectType = "TASK", objectIdParam = "id")
    public Result<Integer> remindTask(@PathVariable Long id) {
        return Result.ok(taskService.remind(id));
    }

    @Operation(summary = "关闭任务", description = "关闭后不再接收新提交")
    @PostMapping("/tasks/{id}/close")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "UPDATE", objectType = "TASK", objectIdParam = "id")
    public Result<Void> closeTask(@PathVariable Long id) {
        taskService.close(id);
        return Result.ok();
    }

    @Operation(summary = "任务提交情况", description = "已提交、未提交、已驳回、已逾期；含商家名称与最近一次提交")
    @GetMapping("/tasks/{id}/receivers")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<PageResult<AdminTaskReceiverView>> taskReceivers(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<TaskReceiverView> rows = taskService.taskReceivers(id, page, size);
        Map<Long, String> names = shopProfileService.shopNames(rows.getList().stream()
                .map(TaskReceiverView::merchantId).collect(Collectors.toSet()));
        List<AdminTaskReceiverView> views = rows.getList().stream()
                .map(row -> AdminTaskReceiverView.of(row, names.get(row.merchantId())))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "任务接收详情", description = "含任务信息、接收者信息与全部提交记录")
    @GetMapping("/tasks/{taskId}/receivers/{receiverId}")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<TaskReceiverDetailView> taskReceiverDetail(@PathVariable Long taskId,
                                                             @PathVariable Long receiverId) {
        TaskReceiverDetailView view = taskService.receiverDetail(taskId, receiverId);
        Map<Long, String> names = shopProfileService.shopNames(Set.of(view.merchantId()));
        return Result.ok(new TaskReceiverDetailView(
                view.taskId(), view.taskTitle(), view.taskRequirement(), view.taskMaterialType(),
                view.taskDeadline(), view.taskStatus(), view.receiverId(), view.merchantId(),
                names.get(view.merchantId()), view.receiverStatus(), view.submitCount(),
                view.lastSubmitTime(), view.overdue(), view.reviewerId(), view.reviewTime(),
                view.submissions()));
    }

    @Operation(summary = "审核任务提交",
            description = "只审核最新一次提交；要求接收者为 SUBMITTED 且最新提交未审核；驳回必须填写意见")
    @PostMapping("/tasks/{id}/receivers/{receiverId}/review")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "AUDIT", objectType = "TASK", objectIdParam = "id")
    public Result<Void> reviewTaskSubmission(@PathVariable Long id,
                                             @PathVariable Long receiverId,
                                             @Valid @RequestBody ReviewRequest request) {
        taskService.review(CurrentUser.adminId(), id, receiverId, request.pass(), request.opinion());
        return Result.ok();
    }

    public record ReviewRequest(@NotNull(message = "审核结论不能为空") Boolean pass,
                                @Size(max = 500, message = "意见过长") String opinion) {
    }
}
