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
import team1.merchant.account.service.UserProfileService;
import team1.merchant.admin.dto.AdminComplaintDetailView;
import team1.merchant.admin.dto.AdminComplaintView;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.admin.service.AdminNameService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.complaint.dto.AdminComplaintRow;
import team1.merchant.complaint.dto.AdminComplaintStats;
import team1.merchant.complaint.dto.ComplaintDetailView;
import team1.merchant.complaint.dto.ComplaintHandleRequest;
import team1.merchant.complaint.service.ComplaintService;
import team1.merchant.order.dto.OrderDetailView;
import team1.merchant.order.service.OrderService;
import team1.merchant.shop.service.ShopProfileService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端投诉处理接口（5.6）。
 */
@Tag(name = "管理端 · 投诉")
@RestController
@RequestMapping("/api/admin/complaints")
@RequiredArgsConstructor
public class AdminComplaintController {

    private final ComplaintService complaintService;
    private final ShopProfileService shopProfileService;
    private final UserProfileService userProfileService;
    private final AdminNameService adminNameService;
    private final OrderService orderService;

    @Operation(summary = "投诉列表",
            description = "可按状态、类型、商家、时间筛选；sort=urgent 时已超时/6 小时内到期优先；含商家名称与用户昵称")
    @GetMapping
    @RequireModule(AdminModule.COMPLAINT)
    public Result<PageResult<AdminComplaintView>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminComplaintRow> rows =
                complaintService.adminRows(status, type, merchantId, start, end, sort, page, size);
        Map<Long, String> shopNames = shopProfileService.shopNames(rows.getList().stream()
                .map(AdminComplaintRow::merchantId).collect(Collectors.toSet()));
        Map<Long, String> nicknames = userProfileService.nicknames(rows.getList().stream()
                .map(AdminComplaintRow::accountId).collect(Collectors.toSet()));
        List<AdminComplaintView> views = rows.getList().stream()
                .map(row -> AdminComplaintView.of(row, shopNames.get(row.merchantId()),
                        nicknames.get(row.accountId())))
                .toList();
        return Result.ok(PageResult.of(views, rows.getTotal(), rows.getPage(), rows.getSize()));
    }

    @Operation(summary = "投诉计数",
            description = "总数、待受理、处理中、待确认、已关闭、受理超时、处理超时、6 小时内即将到期；可按类型、商家、时间筛选")
    @GetMapping("/stats")
    @RequireModule(AdminModule.COMPLAINT)
    public Result<AdminComplaintStats> stats(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(complaintService.adminStats(type, merchantId, start, end));
    }

    @Operation(summary = "投诉详情", description = "含处理进度时间轴、商家名称与用户昵称")
    @GetMapping("/{id}")
    @RequireModule(AdminModule.COMPLAINT)
    public Result<AdminComplaintDetailView> detail(@PathVariable Long id) {
        ComplaintDetailView detail = complaintService.adminDetail(id);
        Long accountId = complaintService.adminAccountId(id);
        Map<Long, String> shopNames = detail.merchantId() == null ? Map.of()
                : shopProfileService.shopNames(Set.of(detail.merchantId()));
        Map<Long, String> nicknames = accountId == null ? Map.of()
                : userProfileService.nicknames(Set.of(accountId));
        return Result.ok(new AdminComplaintDetailView(detail, accountId,
                nicknames.get(accountId), shopNames.get(detail.merchantId())));
    }

    @Operation(summary = "投诉关联订单详情", description = "仅管理员可访问，不做用户/商家归属过滤；投诉无关联订单时返回 40001")
    @GetMapping("/{id}/order")
    @RequireModule(AdminModule.COMPLAINT)
    public Result<OrderDetailView> order(@PathVariable Long id) {
        ComplaintDetailView detail = complaintService.adminDetail(id);
        if (detail.orderId() == null) {
            return Result.fail(team1.merchant.common.error.ErrorCode.ORDER_NOT_FOUND,
                    "该投诉没有关联订单");
        }
        return Result.ok(orderService.adminDetail(detail.orderId()));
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
