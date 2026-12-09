package team1.merchant.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import team1.merchant.account.dto.MeResponse;
import team1.merchant.account.dto.UpdateProfileRequest;
import team1.merchant.account.entity.Account;
import team1.merchant.account.entity.UserProfile;
import team1.merchant.account.service.AccountService;
import team1.merchant.account.service.UserProfileService;
import team1.merchant.common.api.Result;
import team1.merchant.common.port.MerchantIdentity;
import team1.merchant.common.port.MerchantIdentityPort;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.security.LoginUser;

/**
 * 用户端个人中心接口（3.10）。
 *
 * <p>路径前缀 {@code /api/app/user/**} 由 SecurityConfig 的 user 过滤器链保护，
 * 只有 USER 身份的令牌可以访问。账号 ID 只从令牌取，不接受请求参数。</p>
 */
@Tag(name = "用户 · 个人中心")
@RestController
@RequestMapping("/api/app/user/me")
@RequiredArgsConstructor
public class MeController {

    private final AccountService accountService;
    private final UserProfileService userProfileService;
    private final MerchantIdentityPort merchantIdentityPort;

    @Operation(summary = "查看个人资料", description = "返回昵称、头像、性别、常用备注与脱敏手机号")
    @GetMapping
    public Result<MeResponse> me() {
        LoginUser loginUser = CurrentUser.require();
        Account account = accountService.getById(loginUser.accountId());
        UserProfile profile = userProfileService.getOrCreate(account.getId());
        MerchantIdentity merchant = merchantIdentityPort.findByAccountId(account.getId());

        MeResponse response = new MeResponse(
                account.getId(),
                profile.getNickname(),
                profile.getAvatar(),
                profile.getGender(),
                profile.getCommonRemark(),
                accountService.maskedPhone(account),
                !accountService.isPhoneBound(account),
                loginUser.role() == null ? null : loginUser.role().name(),
                loginUser.merchantId(),
                merchant == null ? null : merchant.status());
        return Result.ok(response);
    }

    @Operation(summary = "修改个人资料", description = "只更新请求里出现的字段；手机号不可自助修改")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody UpdateProfileRequest request) {
        userProfileService.update(CurrentUser.accountId(), request);
        return Result.ok();
    }
}
