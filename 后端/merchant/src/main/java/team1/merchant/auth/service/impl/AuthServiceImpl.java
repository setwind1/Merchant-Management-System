package team1.merchant.auth.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team1.merchant.account.entity.Account;
import team1.merchant.account.entity.UserProfile;
import team1.merchant.account.service.AccountService;
import team1.merchant.account.service.UserProfileService;
import team1.merchant.auth.dto.BindPhoneRequest;
import team1.merchant.auth.dto.LoginRequest;
import team1.merchant.auth.dto.LoginResponse;
import team1.merchant.auth.dto.SmsCodeRequest;
import team1.merchant.auth.service.AuthService;
import team1.merchant.auth.token.IssuedToken;
import team1.merchant.auth.token.JwtTokenService;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.port.MerchantIdentity;
import team1.merchant.common.port.MerchantIdentityPort;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.security.LoginUser;
import team1.merchant.common.security.Role;
import team1.merchant.infra.sms.SmsScene;
import team1.merchant.infra.sms.SmsService;
import team1.merchant.infra.wx.WxMiniAppClient;
import team1.merchant.infra.wx.WxSession;

import java.util.List;

/**
 * 认证服务实现（2.1 账号模型三层、5.2 登录流程、5.3 双身份）。
 *
 * <p>三条规则在这里落地：</p>
 * <ol>
 *   <li>首次登录<b>同时建用户档案</b>，保证摊主也能点单；</li>
 *   <li>商家档案待审核 / 已驳回 / 被停用时只影响商家身份，用户身份照常；</li>
 *   <li>身份不是请求参数：切换身份必须重新签发令牌。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final WxMiniAppClient wxMiniAppClient;
    private final AccountService accountService;
    private final UserProfileService userProfileService;
    private final MerchantIdentityPort merchantIdentityPort;
    private final JwtTokenService jwtTokenService;
    private final SmsService smsService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse login(LoginRequest request) {
        WxSession session = wxMiniAppClient.code2Session(request.code());

        Account account = accountService.findByOpenid(session.openid());
        if (account == null) {
            account = accountService.createByOpenid(session.openid(), session.unionid());
        }
        // 封禁/注销在这里拦截，并把封禁原因带给登录页（3.1.3）
        Account active = accountService.requireActive(account.getId());

        MerchantIdentity merchant = merchantIdentityPort.findByAccountId(active.getId());
        List<Role> roles = availableRoles(merchant);
        Role role = resolveRole(active.getLastRole(), roles);
        Long merchantId = role == Role.MERCHANT && merchant != null ? merchant.merchantId() : null;

        IssuedToken issued = jwtTokenService.issue(active.getId(), role, merchantId);
        accountService.touchLogin(active.getId(), role);
        UserProfile profile = userProfileService.getOrCreate(active.getId());

        log.info("登录成功 accountId={} role={} merchantId={}", active.getId(), role, merchantId);
        return buildResponse(issued, role, active, merchant, profile, roles);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse switchRole(Role target) {
        if (target == null || target == Role.ADMIN) {
            throw new BizException(ErrorCode.ROLE_NOT_AVAILABLE);
        }
        LoginUser current = CurrentUser.require();
        if (current.accountId() == null) {
            // 管理端令牌不参与小程序身份切换
            throw new BizException(ErrorCode.ROLE_NOT_AVAILABLE);
        }
        Long accountId = current.accountId();
        Account account = accountService.requireActive(accountId);
        MerchantIdentity merchant = merchantIdentityPort.findByAccountId(accountId);

        if (target == Role.MERCHANT && merchant == null) {
            throw new BizException(ErrorCode.ROLE_NOT_AVAILABLE, "尚未注册商家");
        }
        Long merchantId = target == Role.MERCHANT ? merchant.merchantId() : null;

        IssuedToken issued = jwtTokenService.issue(accountId, target, merchantId);
        accountService.touchLogin(accountId, target);
        UserProfile profile = userProfileService.getOrCreate(accountId);

        log.info("切换身份 accountId={} target={}", accountId, target);
        return buildResponse(issued, target, account, merchant, profile, availableRoles(merchant));
    }

    @Override
    public void logout(String token) {
        LoginUser current = CurrentUser.getOrNull();
        if (current != null) {
            log.info("注销 accountId={} role={}", current.accountId(), current.role());
        }
        jwtTokenService.revoke(token);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindPhone(BindPhoneRequest request) {
        LoginUser current = CurrentUser.require();
        if (current.accountId() == null) {
            throw new BizException(ErrorCode.ROLE_NOT_AVAILABLE);
        }
        accountService.requireActive(current.accountId());
        smsService.verify(request.phone(), SmsScene.BIND_PHONE, request.code());
        accountService.bindPhone(current.accountId(), request.phone());
        smsService.consumeCode(request.phone());
        log.info("绑定手机号成功 accountId={}", current.accountId());
    }

    @Override
    public void sendSmsCode(SmsCodeRequest request) {
        if (request.scene() != SmsScene.BIND_PHONE) {
            throw new BizException(ErrorCode.PARAM_INVALID, "暂不支持该短信场景");
        }
        smsService.sendCode(request.phone(), request.scene());
    }

    // ===================== 内部方法 =====================

    private List<Role> availableRoles(MerchantIdentity merchant) {
        return merchant == null ? List.of(Role.USER) : List.of(Role.USER, Role.MERCHANT);
    }

    /**
     * 双身份时按“上次使用的身份”进入，其余情况一律 USER（2.1）。
     */
    private Role resolveRole(String lastRole, List<Role> roles) {
        if (roles.contains(Role.MERCHANT) && lastRole != null && Role.MERCHANT.name().equalsIgnoreCase(lastRole)) {
            return Role.MERCHANT;
        }
        return Role.USER;
    }

    private LoginResponse buildResponse(IssuedToken issued, Role role, Account account,
                                        MerchantIdentity merchant, UserProfile profile, List<Role> roles) {
        Long merchantId = role == Role.MERCHANT && merchant != null ? merchant.merchantId() : null;
        return new LoginResponse(
                issued.token(),
                TOKEN_TYPE,
                issued.expiresInSeconds(),
                role,
                account.getId(),
                merchantId,
                merchant == null ? null : merchant.status(),
                roles,
                !accountService.isPhoneBound(account),
                profile.getNickname(),
                profile.getAvatar());
    }
}
