package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
import team1.merchant.account.dto.AdminUserView;
import team1.merchant.account.entity.Account;
import team1.merchant.account.entity.UserProfile;
import team1.merchant.account.service.AccountService;
import team1.merchant.account.service.UserProfileService;
import team1.merchant.admin.dto.AdminUserDetail;
import team1.merchant.admin.dto.AdminUserRow;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;
import team1.merchant.common.util.CsvExporter;
import team1.merchant.complaint.service.ComplaintService;
import team1.merchant.order.service.OrderService;
import team1.merchant.shop.dto.MerchantBrief;
import team1.merchant.shop.service.ShopProfileService;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理端用户管理接口（5.7）。
 *
 * <p>查看完整手机号、修改手机号、封禁、注销都属敏感操作：必须填写理由，
 * 审计与业务同事务写入（BR-32、BR-34）。列表/详情的手机号始终脱敏；
 * 导出同样按敏感操作处理，导出内容也是脱敏手机号。</p>
 */
@Tag(name = "管理端 · 用户")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AccountService accountService;
    private final UserProfileService userProfileService;
    private final OrderService orderService;
    private final ComplaintService complaintService;
    private final ShopProfileService shopProfileService;

    @Operation(summary = "用户列表", description = "手机号默认脱敏；可按昵称或完整手机号搜索；含订单数、投诉数与关联商家")
    @GetMapping
    @RequireModule(AdminModule.USER)
    public Result<PageResult<AdminUserRow>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResult<AdminUserView> base = accountService.adminList(keyword, status, page, size);
        List<AdminUserRow> rows = enrich(base.getList());
        return Result.ok(PageResult.of(rows, base.getTotal(), base.getPage(), base.getSize()));
    }

    @Operation(summary = "用户详情", description = "完整资料（手机号仍脱敏）、订单数、投诉数与关联商家；查看明文手机号走独立敏感接口")
    @GetMapping("/{id}")
    @RequireModule(AdminModule.USER)
    public Result<AdminUserDetail> detail(@PathVariable Long id) {
        Account account = accountService.getById(id);
        UserProfile profile = userProfileService.getOrCreate(id);
        Map<Long, Long> orderCounts = orderService.countByAccountIds(Set.of(id));
        Map<Long, Long> complaintCounts = complaintService.countByAccountIds(Set.of(id));
        MerchantBrief merchant = shopProfileService.merchantBriefsByAccountIds(Set.of(id)).get(id);
        return Result.ok(new AdminUserDetail(
                account.getId(), profile.getNickname(), profile.getAvatar(), profile.getGender(),
                profile.getCommonRemark(), accountService.maskedPhone(account), account.getStatus(),
                account.getStatusReason(), account.getCreateTime(), account.getLastLoginTime(),
                orderCounts.getOrDefault(id, 0L), complaintCounts.getOrDefault(id, 0L),
                merchant == null ? null : merchant.merchantId(),
                merchant == null ? null : merchant.shopName(),
                merchant == null ? null : merchant.status()));
    }

    @Operation(summary = "导出用户",
            description = "按当前筛选条件导出 CSV（最多 10000 条）；手机号脱敏；敏感操作，必须填写理由并写审计")
    @GetMapping("/export")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "EXPORT", objectType = "USER", sensitive = true,
            reasonParam = "reason")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam String reason,
            HttpServletResponse response) throws IOException {
        AuditLogContext.reason(reason);
        List<AdminUserRow> rows = enrich(accountService.adminExportList(keyword, status));
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"users.csv\"");
        CsvExporter csv = new CsvExporter(response.getOutputStream());
        csv.header("账号ID", "昵称", "头像", "手机号", "账号状态", "状态原因", "注册时间", "最近登录时间",
                "订单数", "投诉数", "商家ID", "摊位名称", "商家状态");
        for (AdminUserRow row : rows) {
            csv.row(row.accountId() == null ? null : String.valueOf(row.accountId()),
                    row.nickname(), row.avatar(), row.phone(), row.status(), row.statusReason(),
                    format(row.registerTime()), format(row.lastLoginTime()),
                    String.valueOf(row.orderCount()), String.valueOf(row.complaintCount()),
                    row.merchantId() == null ? null : String.valueOf(row.merchantId()),
                    row.shopName(), row.merchantStatus());
        }
        csv.flush();
    }

    private List<AdminUserRow> enrich(List<AdminUserView> views) {
        Set<Long> ids = views.stream().map(AdminUserView::accountId)
                .collect(java.util.stream.Collectors.toSet());
        Map<Long, Long> orderCounts = orderService.countByAccountIds(ids);
        Map<Long, Long> complaintCounts = complaintService.countByAccountIds(ids);
        Map<Long, MerchantBrief> merchants = shopProfileService.merchantBriefsByAccountIds(ids);
        return views.stream().map(view -> {
            MerchantBrief merchant = merchants.get(view.accountId());
            return new AdminUserRow(
                    view.accountId(), view.nickname(), view.avatar(), view.phone(), view.status(),
                    view.statusReason(), view.registerTime(), view.lastLoginTime(),
                    orderCounts.getOrDefault(view.accountId(), 0L),
                    complaintCounts.getOrDefault(view.accountId(), 0L),
                    merchant == null ? null : merchant.merchantId(),
                    merchant == null ? null : merchant.shopName(),
                    merchant == null ? null : merchant.status());
        }).toList();
    }

    private String format(LocalDateTime time) {
        return time == null ? null : time.format(TIME_FORMAT);
    }

    @Operation(summary = "封禁账号", description = "同时阻断用户与商家两个身份；仅 NORMAL 可封禁")
    @PostMapping("/{id}/ban")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "STOP", objectType = "USER", sensitive = true,
            objectIdParam = "id")
    public Result<Void> ban(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        AuditLogContext.reason(request.reason());
        accountService.ban(id, request.reason());
        return Result.ok();
    }

    @Operation(summary = "解封账号", description = "仅 BANNED 可解封；CLOSED 不可解封")
    @PostMapping("/{id}/unban")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "RESUME", objectType = "USER", sensitive = true,
            objectIdParam = "id")
    public Result<Void> unban(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        AuditLogContext.reason(request.reason());
        accountService.unban(id);
        return Result.ok();
    }

    @Operation(summary = "查看完整手机号", description = "处理投诉、核对订单等正当业务需要，必须填写理由")
    @PostMapping("/{id}/phone/view")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "VIEW", objectType = "PHONE", sensitive = true,
            objectIdParam = "id")
    public Result<String> viewPhone(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        AuditLogContext.reason(request.reason());
        return Result.ok(accountService.decryptPhone(id));
    }

    @Operation(summary = "修改手机号", description = "用户申诉且完成人工核验后操作")
    @PutMapping("/{id}/phone")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "UPDATE", objectType = "PHONE", sensitive = true,
            objectIdParam = "id")
    public Result<Void> changePhone(@PathVariable Long id,
                                    @Valid @RequestBody ChangePhoneRequest request) {
        AuditLogContext.reason(request.reason());
        accountService.changePhone(id, request.phone());
        return Result.ok();
    }

    @Operation(summary = "注销账号", description = "软删除：不可登录，历史订单与投诉保留；仅 NORMAL/BANNED 可注销")
    @PostMapping("/{id}/close")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "DELETE", objectType = "USER", sensitive = true,
            objectIdParam = "id")
    public Result<Void> close(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        AuditLogContext.reason(request.reason());
        accountService.close(id, request.reason());
        return Result.ok();
    }

    public record ReasonRequest(@NotBlank(message = "理由不能为空")
                                @Size(max = 255, message = "理由过长") String reason) {
    }

    public record ChangePhoneRequest(
            @NotBlank(message = "手机号不能为空")
            @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确") String phone,

            @NotBlank(message = "理由不能为空")
            @Size(max = 255, message = "理由过长") String reason) {
    }
}
