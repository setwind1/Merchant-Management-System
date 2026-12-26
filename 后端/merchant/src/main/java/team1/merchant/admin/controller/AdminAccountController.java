package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.dto.AdminCreateRequest;
import team1.merchant.admin.dto.AdminResetPasswordRequest;
import team1.merchant.admin.dto.AdminUpdateRequest;
import team1.merchant.admin.dto.AdminView;
import team1.merchant.admin.security.RequireSuperAdmin;
import team1.merchant.admin.service.AdminAccountService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;

import java.util.List;

/**
 * 管理端管理员账号管理（规格 5.1：超级管理员新增管理员并分配模块权限）。
 *
 * <p>只允许超级管理员访问；越权统一返回 10003。</p>
 */
@Tag(name = "管理端 · 管理员账号")
@RestController
@RequestMapping("/api/admin/admins")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    @Operation(summary = "管理员列表", description = "可按账号/姓名关键词、状态筛选")
    @GetMapping
    @RequireSuperAdmin
    public Result<PageResult<AdminView>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adminAccountService.list(keyword, status, page, size));
    }

    @Operation(summary = "模块权限全集", description = "供页面渲染模块勾选项")
    @GetMapping("/modules")
    @RequireSuperAdmin
    public Result<List<String>> modules() {
        return Result.ok(adminAccountService.allModules());
    }

    @Operation(summary = "管理员详情")
    @GetMapping("/{id}")
    @RequireSuperAdmin
    public Result<AdminView> detail(@PathVariable Long id) {
        return Result.ok(adminAccountService.detail(id));
    }

    @Operation(summary = "新增管理员",
            description = "密码强度 8–64 位且含字母和数字；modules 不传默认全部模块，空数组表示无模块权限；isSuper 不可通过接口授予")
    @PostMapping
    @RequireSuperAdmin
    public Result<AdminView> create(@Valid @RequestBody AdminCreateRequest request) {
        return Result.ok(adminAccountService.create(CurrentUser.adminId(), request));
    }

    @Operation(summary = "修改管理员",
            description = "只更新出现字段；isSuper/username 不可修改；modules 不传不修改，空数组清空；不能停用自己或最后一个启用超管")
    @PutMapping("/{id}")
    @RequireSuperAdmin
    public Result<AdminView> update(@PathVariable Long id, @Valid @RequestBody AdminUpdateRequest request) {
        return Result.ok(adminAccountService.update(CurrentUser.adminId(), id, request));
    }

    @Operation(summary = "启用管理员", description = "审计动作 RESUME；启用不改变既有令牌（停用已使旧令牌失效）")
    @PostMapping("/{id}/enable")
    @RequireSuperAdmin
    public Result<AdminView> enable(@PathVariable Long id) {
        return Result.ok(adminAccountService.enable(CurrentUser.adminId(), id));
    }

    @Operation(summary = "停用管理员", description = "不能停用自己或最后一个启用中的超级管理员；停用后旧令牌全部失效")
    @PostMapping("/{id}/disable")
    @RequireSuperAdmin
    public Result<AdminView> disable(@PathVariable Long id) {
        return Result.ok(adminAccountService.disable(CurrentUser.adminId(), id));
    }

    @Operation(summary = "重置他人密码（敏感操作）",
            description = "必须填写理由；不能重置自己；成功后目标管理员所有已签发令牌失效")
    @PostMapping("/{id}/reset-password")
    @RequireSuperAdmin
    public Result<Void> resetPassword(@PathVariable Long id,
                                      @Valid @RequestBody AdminResetPasswordRequest request) {
        adminAccountService.resetPassword(CurrentUser.adminId(), id, request);
        return Result.ok();
    }
}
