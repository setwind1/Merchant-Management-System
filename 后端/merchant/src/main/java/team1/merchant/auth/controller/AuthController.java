package team1.merchant.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.auth.dto.BindPhoneRequest;
import team1.merchant.auth.dto.LoginRequest;
import team1.merchant.auth.dto.LoginResponse;
import team1.merchant.auth.dto.SmsCodeRequest;
import team1.merchant.auth.dto.SwitchRoleRequest;
import team1.merchant.auth.security.JwtAuthenticationFilter;
import team1.merchant.auth.service.AuthService;
import team1.merchant.common.api.Result;

/**
 * 认证接口（白名单与需登录的入口混在 {@code /api/auth} 下，按方法区分）。
 *
 * <p>匿名：{@code /login}、{@code /sms/code}；需登录：{@code /switch-role}、
 * {@code /logout}、{@code /phone/bind}。</p>
 */
@Tag(name = "认证 · 登录与身份")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "微信登录", description = "code 换 openid，匹配或创建账号，返回令牌与可选身份")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "切换身份", description = "仅 USER / MERCHANT；服务端校验档案存在后重新签发令牌")
    @PostMapping("/switch-role")
    public Result<LoginResponse> switchRole(@Valid @RequestBody SwitchRoleRequest request) {
        return Result.ok(authService.switchRole(request.role()));
    }

    @Operation(summary = "注销", description = "把当前令牌的 jti 写入黑名单")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(JwtAuthenticationFilter.resolveToken(request));
        return Result.ok();
    }

    @Operation(summary = "绑定手机号", description = "短信验证码校验通过后写入密文与哈希，手机号不可自助换绑")
    @PostMapping("/phone/bind")
    public Result<Void> bindPhone(@Valid @RequestBody BindPhoneRequest request) {
        authService.bindPhone(request);
        return Result.ok();
    }

    @Operation(summary = "发送短信验证码", description = "同手机号 1 分钟 1 次、1 小时 5 次、1 天 10 次")
    @PostMapping("/sms/code")
    public Result<Void> sendSmsCode(@Valid @RequestBody SmsCodeRequest request) {
        authService.sendSmsCode(request);
        return Result.ok();
    }
}
