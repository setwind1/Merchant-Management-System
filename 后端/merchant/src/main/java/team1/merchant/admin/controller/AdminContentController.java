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
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.content.dto.AnnouncementPublishRequest;
import team1.merchant.content.dto.TaskPublishRequest;
import team1.merchant.content.dto.TaskReceiverView;
import team1.merchant.content.service.AnnouncementService;
import team1.merchant.content.service.TaskService;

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

    @Operation(summary = "发布公告", description = "立即或定时发布；按范围展开接收明细并发站内消息")
    @PostMapping("/announcements")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "PUBLISH", objectType = "ANNOUNCEMENT")
    public Result<Long> publishAnnouncement(@Valid @RequestBody AnnouncementPublishRequest request) {
        return Result.ok(announcementService.publish(CurrentUser.adminId(), request));
    }

    @Operation(summary = "撤回公告", description = "仅未过期公告可撤回")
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
        return Result.ok(taskService.publish(CurrentUser.adminId(), request));
    }

    @Operation(summary = "关闭任务", description = "关闭后不再接收新提交")
    @PostMapping("/tasks/{id}/close")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    @AuditLog(module = "ANNOUNCEMENT_TASK", action = "UPDATE", objectType = "TASK", objectIdParam = "id")
    public Result<Void> closeTask(@PathVariable Long id) {
        taskService.close(id);
        return Result.ok();
    }

    @Operation(summary = "任务提交情况", description = "已提交、未提交、已驳回、已逾期")
    @GetMapping("/tasks/{id}/receivers")
    @RequireModule(AdminModule.ANNOUNCEMENT_TASK)
    public Result<PageResult<TaskReceiverView>> taskReceivers(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(taskService.taskReceivers(id, page, size));
    }

    @Operation(summary = "审核任务提交", description = "驳回必须填写意见；结论以最新一条提交为准")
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
