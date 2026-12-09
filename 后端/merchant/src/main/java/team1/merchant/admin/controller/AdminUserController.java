package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import team1.merchant.account.service.AccountService;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.security.RequireModule;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.audit.AuditLog;
import team1.merchant.common.audit.AuditLogContext;

/**
 * 管理端用户管理接口（5.7）。
 *
 * <p>查看完整手机号、修改手机号、封禁、注销都属敏感操作：必须填写理由，
 * 审计与业务同事务写入（BR-32、BR-34）。</p>
 */
@Tag(name = "管理端 · 用户")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AccountService accountService;

    @Operation(summary = "用户列表", description = "手机号默认脱敏；可按昵称或完整手机号搜索")
    @GetMapping
    @RequireModule(AdminModule.USER)
    public Result<PageResult<AdminUserView>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(accountService.adminList(keyword, status, page, size));
    }

    @Operation(summary = "封禁账号", description = "同时阻断用户与商家两个身份")
    @PostMapping("/{id}/ban")
    @RequireModule(AdminModule.USER)
    @AuditLog(module = "USER", action = "STOP", objectType = "USER", sensitive = true,
            objectIdParam = "id")
    public Result<Void> ban(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        AuditLogContext.reason(request.reason());
        accountService.ban(id, request.reason());
        return Result.ok();
    }

    @Operation(summary = "解封账号")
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

    @Operation(summary = "注销账号", description = "软删除：不可登录，历史订单与投诉保留")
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
