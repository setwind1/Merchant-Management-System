package team1.merchant.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.admin.captcha.CaptchaService;
import team1.merchant.admin.dto.AdminLoginRequest;
import team1.merchant.admin.dto.AdminLoginResponse;
import team1.merchant.admin.dto.ChangePasswordRequest;
import team1.merchant.admin.service.AdminAuthService;
import team1.merchant.auth.security.JwtAuthenticationFilter;
import team1.merchant.common.api.Result;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.util.IpUtils;

/**
 * 管理端认证接口（5.1）。
 *
 * <p>{@code /api/admin/auth/captcha} 与 {@code /api/admin/auth/login} 是白名单，
 * 其余 {@code /api/admin/**} 需要 ADMIN 令牌。</p>
 */
@Tag(name = "管理端 · 认证")
@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;
    private final CaptchaService captchaService;

    @Operation(summary = "获取图形验证码", description = "返回 captchaId 与 base64 图片，2 分钟内有效")
    @GetMapping("/captcha")
    public Result<CaptchaService.CaptchaView> captcha() {
        return Result.ok(captchaService.generate());
    }

    @Operation(summary = "管理员登录", description = "账号密码 + 图形验证码；连续 5 次失败锁定 10 分钟")
    @PostMapping("/login")
    public Result<AdminLoginResponse> login(@Valid @RequestBody AdminLoginRequest request,
                                            HttpServletRequest servletRequest) {
        return Result.ok(adminAuthService.login(request, IpUtils.getClientIp(servletRequest)));
    }

    @Operation(summary = "管理员注销")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        adminAuthService.logout(JwtAuthenticationFilter.resolveToken(request));
        return Result.ok();
    }

    @Operation(summary = "修改自身密码",
            description = "校验原密码与新密码强度；成功后该管理员所有已签发令牌失效，需重新登录")
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        adminAuthService.changePassword(CurrentUser.adminId(), request.oldPassword(), request.newPassword());
        return Result.ok();
    }
}
