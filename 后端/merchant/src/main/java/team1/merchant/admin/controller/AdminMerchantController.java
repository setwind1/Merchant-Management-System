package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.admin.service.AdminNameService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.shop.dto.AdminMerchantDetailResponse;
import team1.merchant.shop.dto.ApplicationAuditRequest;
import team1.merchant.shop.dto.ApplicationDetailView;
import team1.merchant.shop.dto.PendingApplicationView;
import team1.merchant.shop.dto.ShopProfileResponse;
import team1.merchant.shop.dto.UpdateLocationRequest;
import team1.merchant.shop.service.ShopApplicationService;
import team1.merchant.shop.service.ShopLocationService;
import team1.merchant.shop.service.ShopProfileService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * 管理端商家审核与档案接口（5.2、5.3）。
 */
@Tag(name = "管理端 · 商家")
@RestController
@RequestMapping("/api/admin/merchants")
@RequiredArgsConstructor
public class AdminMerchantController {

    private final ShopApplicationService shopApplicationService;
    private final ShopProfileService shopProfileService;
    private final ShopLocationService shopLocationService;
    private final AdminNameService adminNameService;

    @Operation(summary = "待审核列表", description = "按提交时间升序，等待超过 48 小时标红")
    @GetMapping("/pending")
    @RequireModule(AdminModule.MERCHANT_AUDIT)
    public Result<PageResult<PendingApplicationView>> pending(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(shopApplicationService.pending(page, size));
    }

    @Operation(summary = "查看申请详情",
            description = "按该申请版本的快照返回本次提交资料、资质、待审核项定义与逐项结果；不读当前档案")
    @GetMapping("/applications/{id}")
    @RequireModule(AdminModule.MERCHANT_AUDIT)
    public Result<ApplicationDetailView> application(@PathVariable Long id) {
        return Result.ok(enrichAuditorName(shopApplicationService.adminDetail(id)));
    }

    @Operation(summary = "申请历史版本", description = "该商家历次提交的本版资料、资质与逐项审核结果，按版本倒序")
    @GetMapping("/{merchantId}/applications")
    @RequireModule(AdminModule.MERCHANT_AUDIT)
    public Result<List<ApplicationDetailView>> applicationHistory(@PathVariable Long merchantId) {
        return Result.ok(enrichAuditorNames(shopApplicationService.adminHistory(merchantId)));
    }

    @Operation(summary = "逐项审核",
            description = "以资料项配置为准校验 itemId；全部通过转休息中；任一项不通过即驳回，不通过项必须填意见，驳回时总体意见留空")
    @PostMapping("/applications/{id}/audit")
    @RequireModule(AdminModule.MERCHANT_AUDIT)
    @AuditLog(module = "MERCHANT_AUDIT", action = "AUDIT", objectType = "MERCHANT",
            objectIdParam = "id")
    public Result<ApplicationDetailView> audit(@PathVariable Long id,
                                               @Valid @RequestBody ApplicationAuditRequest request) {
        return Result.ok(enrichAuditorName(shopApplicationService.audit(CurrentUser.adminId(), id, request)));
    }

    private ApplicationDetailView enrichAuditorName(ApplicationDetailView app) {
        if (app.auditorId() == null) {
            return app;
        }
        java.util.Map<Long, String> names = adminNameService.adminNames(Set.of(app.auditorId()));
        return ApplicationDetailView.of(app, names.get(app.auditorId()));
    }

    @Operation(summary = "商家列表", description = "按名称搜索、按状态筛选")
    @GetMapping
    @RequireModule(AdminModule.MERCHANT_PROFILE)
    public Result<PageResult<ShopProfileResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(shopProfileService.adminList(keyword, status, page, size));
    }

    @Operation(summary = "商家档案详情",
            description = "档案 + 资质（含有效期）+ 历次审核版本 + 信息变更记录 + 定位变更记录；投诉/巡检记录走各自管理端列表按商家筛选")
    @GetMapping("/{id}")
    @RequireModule(AdminModule.MERCHANT_PROFILE)
    public Result<AdminMerchantDetailResponse> detail(@PathVariable Long id) {
        AdminMerchantDetailResponse base = shopProfileService.adminDetail(id);
        List<ApplicationDetailView> applications = shopApplicationService.adminHistory(id);
        List<ApplicationDetailView> enriched = enrichAuditorNames(applications);
        return Result.ok(new AdminMerchantDetailResponse(base.profile(), base.qualifications(),
                enriched, base.changeLogs(), base.locationLogs()));
    }

    private List<ApplicationDetailView> enrichAuditorNames(List<ApplicationDetailView> applications) {
        java.util.Map<Long, String> names = adminNameService.adminNames(applications.stream()
                .map(ApplicationDetailView::auditorId).collect(java.util.stream.Collectors.toSet()));
        return applications.stream().map(app -> ApplicationDetailView.of(app, names.get(app.auditorId())))
                .toList();
    }

    @Operation(summary = "停用商家", description = "必须填写原因；恢复后状态为休息中")
    @PostMapping("/{id}/disable")
    @RequireModule(AdminModule.MERCHANT_PROFILE)
    @AuditLog(module = "MERCHANT_PROFILE", action = "STOP", objectType = "MERCHANT",
            sensitive = true, objectIdParam = "id")
    public Result<Void> disable(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        AuditLogContext.reason(request.reason());
        AuditLogContext.snapshotBefore(shopProfileService.getProfile(id));
        shopProfileService.disableByAdmin(id, request.reason());
        AuditLogContext.snapshotAfter(shopProfileService.getProfile(id));
        return Result.ok();
    }

    @Operation(summary = "恢复商家", description = "恢复后需重新开始营业")
    @PostMapping("/{id}/enable")
    @RequireModule(AdminModule.MERCHANT_PROFILE)
    @AuditLog(module = "MERCHANT_PROFILE", action = "RESUME", objectType = "MERCHANT",
            objectIdParam = "id")
    public Result<Void> enable(@PathVariable Long id) {
        shopProfileService.restoreByAdmin(id);
        return Result.ok();
    }

    @Operation(summary = "修正位置", description = "必须填写原因，用于处理虚假定位举报")
    @PutMapping("/{id}/location")
    @RequireModule(AdminModule.MERCHANT_PROFILE)
    @AuditLog(module = "MERCHANT_PROFILE", action = "UPDATE", objectType = "MERCHANT",
            sensitive = true, objectIdParam = "id")
    public Result<Void> correctLocation(@PathVariable Long id,
                                        @Valid @RequestBody LocationCorrectRequest request) {
        AuditLogContext.reason(request.reason());
        UpdateLocationRequest location = new UpdateLocationRequest(
                request.lng(), request.lat(), request.address(), request.stallMark());
        shopLocationService.correctByAdmin(id, CurrentUser.adminId(), location, request.reason());
        return Result.ok();
    }

    public record ReasonRequest(@NotBlank(message = "原因不能为空")
                                @Size(max = 255, message = "原因过长") String reason) {
    }

    public record LocationCorrectRequest(
            @NotNull(message = "经度不能为空")
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal lng,
            @NotNull(message = "纬度不能为空")
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal lat,
            @Size(max = 255) String address,
            @Size(max = 100) String stallMark,
            @NotBlank(message = "修正原因不能为空")
            @Size(max = 255) String reason) {
    }
}
