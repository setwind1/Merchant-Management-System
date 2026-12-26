package team1.merchant.admin.security;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.mapper.AdminMapper;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.security.LoginUser;

/**
 * 超级管理员权限切面。
 *
 * <p>放在模块权限切面（{@code LOWEST_PRECEDENCE - 50}）外层、审计切面（{@code LOWEST_PRECEDENCE}）
 * 外层：越权请求在进入业务前被拦下，不会写业务审计。</p>
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 60)
@RequiredArgsConstructor
public class RequireSuperAdminAspect {

    private static final String STATUS_ENABLED = "ENABLED";

    private final AdminMapper adminMapper;

    @Around("@annotation(requireSuperAdmin)")
    public Object around(ProceedingJoinPoint joinPoint, RequireSuperAdmin requireSuperAdmin) throws Throwable {
        LoginUser loginUser = CurrentUser.require();
        if (loginUser.adminId() == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        Admin admin = adminMapper.selectById(loginUser.adminId());
        if (admin == null || !STATUS_ENABLED.equals(admin.getStatus())
                || !Integer.valueOf(1).equals(admin.getIsSuper())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return joinPoint.proceed();
    }
}
