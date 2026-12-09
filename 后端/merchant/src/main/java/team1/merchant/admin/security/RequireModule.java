package team1.merchant.admin.security;

import team1.merchant.admin.enums.AdminModule;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理端模块权限（5.5）：标注在 Controller 方法上，由 {@link ModulePermissionAspect} 校验。
 *
 * <p>超级管理员默认拥有全部模块；普通管理员按 {@code admin_module_permission} 判断。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireModule {

    AdminModule value();
}
