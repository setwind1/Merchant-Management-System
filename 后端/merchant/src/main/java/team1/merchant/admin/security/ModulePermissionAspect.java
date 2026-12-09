package team1.merchant.admin.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import team1.merchant.admin.entity.Admin;
import team1.merchant.admin.entity.AdminModulePermission;
import team1.merchant.admin.mapper.AdminMapper;
import team1.merchant.admin.mapper.AdminModulePermissionMapper;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.CurrentUser;
import team1.merchant.common.security.LoginUser;

/**
 * 模块权限切面：越权请求直接拒绝，错误码 70001。
 *
 * <p>放在审计切面外层（order 更小）：越权请求在进入业务前就被拦下，不会写业务审计。</p>
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 50)
@RequiredArgsConstructor
public class ModulePermissionAspect {

    private static final String STATUS_ENABLED = "ENABLED";

    private final AdminMapper adminMapper;
    private final AdminModulePermissionMapper permissionMapper;

    @Around("@annotation(requireModule)")
    public Object around(ProceedingJoinPoint joinPoint, RequireModule requireModule) throws Throwable {
        LoginUser loginUser = CurrentUser.require();
        if (loginUser.adminId() == null) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        Admin admin = adminMapper.selectById(loginUser.adminId());
        if (admin == null || !STATUS_ENABLED.equals(admin.getStatus())) {
            throw new BizException(ErrorCode.MODULE_PERMISSION_DENIED);
        }
        if (!Integer.valueOf(1).equals(admin.getIsSuper())) {
            Long count = permissionMapper.selectCount(new LambdaQueryWrapper<AdminModulePermission>()
                    .eq(AdminModulePermission::getAdminId, loginUser.adminId())
                    .eq(AdminModulePermission::getModule, requireModule.value().name()));
            if (count == null || count == 0) {
                throw new BizException(ErrorCode.MODULE_PERMISSION_DENIED);
            }
        }
        return joinPoint.proceed();
    }
}
