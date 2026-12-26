package team1.merchant.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import team1.merchant.admin.captcha.CaptchaService;
import team1.merchant.admin.dto.AdminLoginRequest;
import team1.merchant.admin.dto.AdminLoginResponse;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.entity.AdminModulePermission;
import team1.merchant.admin.enums.AdminModule;
import team1.merchant.admin.mapper.AdminMapper;
import team1.merchant.admin.mapper.AdminModulePermissionMapper;
import team1.merchant.admin.service.AdminAuthAuditService;
import team1.merchant.admin.service.AdminAuthService;
import team1.merchant.admin.service.AdminPasswordPolicy;
import team1.merchant.auth.token.IssuedToken;
import team1.merchant.auth.token.JwtTokenService;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.security.LoginUser;
import team1.merchant.common.security.Role;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 管理端认证实现。
 *
 * <p>连续 5 次密码错误锁定 10 分钟（5.1）；锁定期间即使密码正确也拒绝，
 * 避免通过时间差判断账号是否存在。</p>
 *
 * <p>注意：{@link #login} 故意不加 {@code @Transactional}——登录失败时
 * {@link #recordFailure} 对失败次数/锁定时间的更新必须落库，不能被登录失败的
 * 异常回滚；成功路径的几次独立更新也不要求原子性。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final int LOCK_MINUTES = 10;
    private static final String STATUS_ENABLED = "ENABLED";
    private static final String TOKEN_TYPE = "Bearer";

    private final AdminMapper adminMapper;
    private final AdminModulePermissionMapper permissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final CaptchaService captchaService;
    private final JwtTokenService jwtTokenService;
    private final AdminAuthAuditService adminAuthAuditService;

    @Override
    public AdminLoginResponse login(AdminLoginRequest request, String ip) {
        String username = request.username() == null ? null : request.username().trim();
        Admin admin = null;
        try {
            captchaService.verify(request.captchaId(), request.captchaCode());

            admin = adminMapper.selectOne(new LambdaQueryWrapper<Admin>()
                    .eq(Admin::getUsername, username)
                    .last("limit 1"));
            if (admin == null) {
                throw new BizException(ErrorCode.ADMIN_LOGIN_FAILED);
            }
            if (!STATUS_ENABLED.equals(admin.getStatus())) {
                throw new BizException(ErrorCode.ADMIN_DISABLED);
            }
            LocalDateTime now = LocalDateTime.now();
            if (admin.getLockUntil() != null && admin.getLockUntil().isAfter(now)) {
                throw new BizException(ErrorCode.ADMIN_LOCKED);
            }
            if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
                recordFailure(admin);
                throw new BizException(ErrorCode.ADMIN_LOGIN_FAILED);
            }

            adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                    .eq(Admin::getId, admin.getId())
                    .set(Admin::getLoginFailCount, 0)
                    .set(Admin::getLockUntil, null)
                    .set(Admin::getLastLoginTime, now)
                    .set(Admin::getLastLoginIp, ip));

            IssuedToken issued = jwtTokenService.issue(admin.getId(), Role.ADMIN, null,
                    tokenVersionOf(admin));
            boolean superAdmin = Integer.valueOf(1).equals(admin.getIsSuper());
            List<String> modules = superAdmin ? allModules() : grantedModules(admin.getId());
            log.info("管理员登录 adminId={} username={}", admin.getId(), admin.getUsername());
            adminAuthAuditService.recordLoginSuccess(admin.getId(), username);
            return new AdminLoginResponse(issued.token(), TOKEN_TYPE, issued.expiresInSeconds(),
                    admin.getId(), admin.getUsername(), admin.getRealName(), superAdmin, modules);
        } catch (BizException e) {
            // 已定位到账号时（如密码错误、账号锁定/停用）记录管理员 ID；账号不存在或验证码失败时为空
            adminAuthAuditService.recordLoginFailure(admin == null ? null : admin.getId(),
                    username, e.getMessage());
            throw e;
        }
    }

    @Override
    public void logout(String token) {
        LoginUser current = CurrentUser.getOrNull();
        if (current != null && current.isAdmin() && current.adminId() != null) {
            Admin admin = adminMapper.selectById(current.adminId());
            adminAuthAuditService.recordLogout(current.adminId(),
                    admin == null ? null : admin.getUsername());
        }
        jwtTokenService.revoke(token);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long adminId, String oldPassword, String newPassword) {
        Admin admin = adminMapper.selectById(adminId);
        if (admin == null || !STATUS_ENABLED.equals(admin.getStatus())) {
            throw new BizException(ErrorCode.ADMIN_DISABLED);
        }
        if (!StringUtils.hasText(oldPassword)
                || !passwordEncoder.matches(oldPassword, admin.getPasswordHash())) {
            throw new BizException(ErrorCode.OLD_PASSWORD_INCORRECT);
        }
        AdminPasswordPolicy.validate(newPassword);
        if (passwordEncoder.matches(newPassword, admin.getPasswordHash())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "新密码不能与原密码相同");
        }
        // 密码更新与令牌版本递增、锁定状态清空必须在同一事务内
        adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                .eq(Admin::getId, adminId)
                .set(Admin::getPasswordHash, passwordEncoder.encode(newPassword))
                .set(Admin::getTokenVersion, tokenVersionOf(admin) + 1)
                .set(Admin::getLoginFailCount, 0)
                .set(Admin::getLockUntil, null));
        adminAuthAuditService.recordPasswordChanged(adminId, admin.getUsername());
        log.info("管理员修改密码 adminId={}", adminId);
    }

    private int tokenVersionOf(Admin admin) {
        return admin.getTokenVersion() == null ? 1 : admin.getTokenVersion();
    }

    private void recordFailure(Admin admin) {
        adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                .eq(Admin::getId, admin.getId())
                .setSql("login_fail_count = login_fail_count + 1"));
        Admin latest = adminMapper.selectById(admin.getId());
        int failures = latest == null || latest.getLoginFailCount() == null ? 0 : latest.getLoginFailCount();
        if (failures >= MAX_LOGIN_FAILURES) {
            adminMapper.update(null, new LambdaUpdateWrapper<Admin>()
                    .eq(Admin::getId, admin.getId())
                    .set(Admin::getLockUntil, LocalDateTime.now().plusMinutes(LOCK_MINUTES))
                    .set(Admin::getLoginFailCount, 0));
            log.warn("管理员连续登录失败达上限，锁定 {} 分钟 adminId={}", LOCK_MINUTES, admin.getId());
        }
    }

    private List<String> grantedModules(Long adminId) {
        return permissionMapper.selectList(new LambdaQueryWrapper<AdminModulePermission>()
                        .eq(AdminModulePermission::getAdminId, adminId))
                .stream()
                .map(AdminModulePermission::getModule)
                .toList();
    }

    private List<String> allModules() {
        return Arrays.stream(AdminModule.values()).map(Enum::name).toList();
    }
}
