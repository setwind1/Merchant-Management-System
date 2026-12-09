package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
import team1.merchant.complaint.dto.ComplaintCardView;
import team1.merchant.complaint.dto.ComplaintDetailView;
import team1.merchant.complaint.dto.ComplaintHandleRequest;
import team1.merchant.complaint.service.ComplaintService;

import java.time.LocalDate;

/**
 * 管理端投诉处理接口（5.6）。
 */
@Tag(name = "管理端 · 投诉")
@RestController
@RequestMapping("/api/admin/complaints")
@RequiredArgsConstructor
public class AdminComplaintController {

    private final ComplaintService complaintService;

    @Operation(summary = "投诉列表", description = "可按状态、类型、商家、时间筛选")
    @GetMapping
    @RequireModule(AdminModule.COMPLAINT)
    public Result<PageResult<ComplaintCardView>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(complaintService.adminList(status, type, merchantId, start, end, page, size));
    }

    @Operation(summary = "投诉详情", description = "含处理进度时间轴")
    @GetMapping("/{id}")
    @RequireModule(AdminModule.COMPLAINT)
    public Result<ComplaintDetailView> detail(@PathVariable Long id) {
        return Result.ok(complaintService.adminDetail(id));
    }

    @Operation(summary = "受理投诉")
    @PostMapping("/{id}/accept")
    @RequireModule(AdminModule.COMPLAINT)
    @AuditLog(module = "COMPLAINT", action = "UPDATE", objectType = "COMPLAINT", objectIdParam = "id")
    public Result<Void> accept(@PathVariable Long id) {
        complaintService.accept(CurrentUser.adminId(), id);
        return Result.ok();
    }

    @Operation(summary = "提交处理结果", description = "措施为整改时自动生成整改任务，为停用时停用商家")
    @PostMapping("/{id}/handle")
    @RequireModule(AdminModule.COMPLAINT)
    @AuditLog(module = "COMPLAINT", action = "HANDLE", objectType = "COMPLAINT", objectIdParam = "id")
    public Result<Void> handle(@PathVariable Long id,
                               @Valid @RequestBody ComplaintHandleRequest request) {
        complaintService.handle(CurrentUser.adminId(), id, request);
        return Result.ok();
    }

    @Operation(summary = "申诉复核", description = "复核结论为最终结论")
    @PostMapping("/{id}/appeal-review")
    @RequireModule(AdminModule.COMPLAINT)
    @AuditLog(module = "COMPLAINT", action = "AUDIT", objectType = "COMPLAINT", objectIdParam = "id")
    public Result<Void> reviewAppeal(@PathVariable Long id,
                                     @Valid @RequestBody AppealReviewRequest request) {
        complaintService.reviewAppeal(CurrentUser.adminId(), id, request.opinion());
        return Result.ok();
    }

    public record AppealReviewRequest(
            @Size(max = 1000, message = "复核意见过长") String opinion) {
    }
}
