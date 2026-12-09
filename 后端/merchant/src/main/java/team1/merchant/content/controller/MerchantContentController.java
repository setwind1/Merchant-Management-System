package team1.merchant.content.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.content.dto.AnnouncementCardView;
import team1.merchant.content.dto.AnnouncementDetailView;
import team1.merchant.content.dto.TaskCardView;
import team1.merchant.content.dto.TaskDetailView;
import team1.merchant.content.dto.TaskSubmitRequest;
import team1.merchant.content.service.AnnouncementService;
import team1.merchant.content.service.TaskService;

/**
 * 商家端公告与任务接口（4.8）。
 */
@Tag(name = "商家 · 公告与任务")
@RestController
@RequestMapping("/api/app/merchant")
@RequiredArgsConstructor
public class MerchantContentController {

    private final AnnouncementService announcementService;
    private final TaskService taskService;

    @Operation(summary = "公告列表", description = "只返回下发给当前商家的公告")
    @GetMapping("/announcements")
    public Result<PageResult<AnnouncementCardView>> announcements(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(announcementService.merchantList(CurrentUser.merchantId(), page, size));
    }

    @Operation(summary = "公告详情", description = "进入即上报已读回执")
    @GetMapping("/announcements/{id}")
    public Result<AnnouncementDetailView> announcement(@PathVariable Long id) {
        return Result.ok(announcementService.merchantDetail(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "任务列表", description = "status 为接收状态：WAIT_SUBMIT 等")
    @GetMapping("/tasks")
    public Result<PageResult<TaskCardView>> tasks(@RequestParam(required = false) String status,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(taskService.merchantList(CurrentUser.merchantId(), status, page, size));
    }

    @Operation(summary = "任务详情", description = "含提交记录与审核意见")
    @GetMapping("/tasks/{id}")
    public Result<TaskDetailView> task(@PathVariable Long id) {
        return Result.ok(taskService.merchantDetail(CurrentUser.merchantId(), id));
    }

    @Operation(summary = "提交任务材料", description = "可多次提交，以最后一次为准；逾期后不再接收")
    @PostMapping("/tasks/{id}/submit")
    public Result<Void> submit(@PathVariable Long id, @Valid @RequestBody TaskSubmitRequest request) {
        taskService.submit(CurrentUser.merchantId(), id, request);
        return Result.ok();
    }
}
