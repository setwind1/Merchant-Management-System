package team1.merchant.admin.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 超级管理员权限：标注在管理端 Controller 方法上，由 {@link RequireSuperAdminAspect} 校验。
 *
 * <p>检查当前为 ADMIN 令牌、管理员存在且状态为 ENABLED、{@code isSuper=1}。
 * 越权统一返回 10003（与 {@code @RequireModule} 区分，不混用 70001）。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireSuperAdmin {
}
