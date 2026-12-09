package team1.merchant.common.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 审计日志注解（见《后端总体设计文档》11.5、D-13）。
 *
 * <p>业务模块只加注解，不直接依赖 admin 模块；写入由 common 的切面完成。</p>
 *
 * <p>两级写入时机：</p>
 * <table border="1">
 *   <tr><th>级别</th><th>写入时机</th><th>失败后果</th></tr>
 *   <tr><td>{@code sensitive = true}</td><td>业务事务内同步写</td><td>审计写失败，业务回滚</td></tr>
 *   <tr><td>{@code sensitive = false}</td><td>事务提交后异步写</td><td>只记本地日志，不影响业务</td></tr>
 * </table>
 *
 * <p>敏感操作（停用商家、修改用户手机号、导出数据、查看完整手机号）必须填写操作理由，
 * 理由通过 {@link #reasonParam()} 指定的方法参数传入；为空时切面抛 70003。</p>
 *
 * <p>变更前后的快照由业务代码显式调用 {@link AuditLogContext#snapshotBefore(Object)} /
 * {@link AuditLogContext#snapshotAfter(Object)} 提供，切面不通过反射猜实体。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {

    /**
     * 所属模块，取值与 audit_log.module 注释一致：
     * AUTH / MERCHANT_AUDIT / MERCHANT_PROFILE / ANNOUNCEMENT_TASK / INSPECTION /
     * COMPLAINT / USER / AUDIT_LOG / FILE。
     */
    String module();

    /**
     * 操作类型，取值与 audit_log.action 注释一致：
     * CREATE / UPDATE / DELETE / PUBLISH / WITHDRAW / AUDIT / STOP / RESUME / EXPORT /
     * VIEW / LOGIN / LOGOUT。
     */
    String action();

    /**
     * 对象类型：MERCHANT / COMPLAINT / ANNOUNCEMENT / TASK / INSPECTION / USER / PHONE / ORDER。
     */
    String objectType() default "";

    /**
     * 是否敏感操作。敏感操作在业务事务内同步写，且必须提供操作理由。
     */
    boolean sensitive() default false;

    /**
     * 承载“操作理由”的方法参数名（需编译时开启 {@code -parameters}）。
     * 敏感操作未指定或取值为空时，切面抛 70003。
     */
    String reasonParam() default "";

    /**
     * 承载“对象 ID”的方法参数名。留空时取 {@link AuditLogContext#objectId(Long)} 设置的值。
     */
    String objectIdParam() default "";
}
