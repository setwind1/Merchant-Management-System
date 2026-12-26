package team1.merchant.common.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.common.security.CurrentUserHolder;
import team1.merchant.common.security.LoginUser;
import team1.merchant.common.util.IpUtils;

import java.time.LocalDateTime;

/**
 * 审计日志切面（见 11.5、D-13）。
 *
 * <p>写入分两级：敏感操作在业务事务内同步写（写失败业务回滚），普通操作在事务提交后
 * 异步写（失败只记日志）。</p>
 *
 * <p><b>顺序很关键</b>：切面 order 取 {@code LOWEST_PRECEDENCE}，而事务拦截器在
 * {@code TransactionConfig} 里被配置成 {@code LOWEST_PRECEDENCE - 100}（更外层），
 * 这样切面跑在事务内部，敏感操作的 insert 与业务写同一事务。</p>
 */
@Slf4j
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
public class AuditLogAspect {

    private static final int MAX_MODULE_LENGTH = 30;
    private static final int MAX_ACTION_LENGTH = 50;
    private static final int MAX_OBJECT_TYPE_LENGTH = 30;
    private static final int MAX_IP_LENGTH = 45;
    private static final int MAX_OPERATOR_NAME_LENGTH = 50;
    private static final int MAX_REASON_LENGTH = 255;
    private static final int MAX_FAIL_REASON_LENGTH = 255;
    private static final String RESULT_SUCCESS = "SUCCESS";
    private static final String RESULT_FAIL = "FAIL";
    private static final String ROLE_SYSTEM = "SYSTEM";

    private final AuditLogWriter auditLogWriter;
    private final AuditSnapshotMasker auditSnapshotMasker;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        AuditLogContext.clear();

        AuditLogRecord record = buildBaseRecord(joinPoint, auditLog);
        // 敏感操作如果显式声明了理由参数，先校验，避免白白执行业务
        if (auditLog.sensitive() && StringUtils.hasText(auditLog.reasonParam())
                && !StringUtils.hasText(record.getReason())) {
            throw new BizException(ErrorCode.REASON_REQUIRED);
        }

        try {
            Object result = joinPoint.proceed();
            fillFromContext(record);
            // 写入前对敏感字段掩码，避免明文手机号/证件号进入审计表
            auditSnapshotMasker.mask(record);

            if (auditLog.sensitive()) {
                if (!StringUtils.hasText(record.getReason())) {
                    // 业务执行完仍没有理由：拒绝本次操作，由事务整体回滚
                    throw new BizException(ErrorCode.REASON_REQUIRED);
                }
                writeSensitive(record);
            } else {
                writeAfterCommit(record);
            }
            return result;
        } catch (Throwable e) {
            record.setResult(RESULT_FAIL);
            record.setFailReason(truncate(resolveMessage(e), MAX_FAIL_REASON_LENGTH));
            auditSnapshotMasker.mask(record);
            writeFailureQuietly(record);
            throw e;
        } finally {
            AuditLogContext.clear();
        }
    }

    // ===================== 记录组装 =====================

    private AuditLogRecord buildBaseRecord(ProceedingJoinPoint joinPoint, AuditLog auditLog) {
        AuditLogRecord record = new AuditLogRecord();
        record.setModule(truncate(auditLog.module(), MAX_MODULE_LENGTH));
        record.setAction(truncate(auditLog.action(), MAX_ACTION_LENGTH));
        record.setObjectType(truncate(auditLog.objectType(), MAX_OBJECT_TYPE_LENGTH));
        record.setResult(RESULT_SUCCESS);
        record.setCreateTime(LocalDateTime.now());
        record.setIp(truncate(IpUtils.currentIp(), MAX_IP_LENGTH));

        LoginUser loginUser = CurrentUserHolder.get();
        if (loginUser == null) {
            record.setOperatorRole(ROLE_SYSTEM);
        } else {
            record.setOperatorId(loginUser.operatorId());
            record.setOperatorRole(loginUser.role() == null ? ROLE_SYSTEM : loginUser.role().name());
        }

        Object objectIdArg = findArg(joinPoint, auditLog.objectIdParam());
        if (objectIdArg != null) {
            record.setObjectId(toLong(objectIdArg));
        }
        Object reasonArg = findArg(joinPoint, auditLog.reasonParam());
        if (reasonArg != null) {
            record.setReason(truncate(String.valueOf(reasonArg), MAX_REASON_LENGTH));
        }
        return record;
    }

    private void fillFromContext(AuditLogRecord record) {
        AuditLogContext.Snapshot snapshot = AuditLogContext.current();
        if (snapshot == null) {
            return;
        }
        if (record.getBeforeSnapshot() == null) {
            record.setBeforeSnapshot(snapshot.beforeJson());
        }
        if (record.getAfterSnapshot() == null) {
            record.setAfterSnapshot(snapshot.afterJson());
        }
        if (record.getObjectId() == null) {
            record.setObjectId(snapshot.objectId());
        }
        if (!StringUtils.hasText(record.getReason())) {
            record.setReason(truncate(snapshot.reason(), MAX_REASON_LENGTH));
        }
        if (!StringUtils.hasText(record.getOperatorName())) {
            record.setOperatorName(truncate(snapshot.operatorName(), MAX_OPERATOR_NAME_LENGTH));
        }
    }

    // ===================== 写入 =====================

    private void writeSensitive(AuditLogRecord record) {
        try {
            auditLogWriter.writeInTransaction(record);
        } catch (RuntimeException e) {
            // 宁可操作不成功，也不能无痕（BR-32）：审计写失败让业务回滚
            log.error("敏感操作审计写入失败，业务回滚 module={} action={}", record.getModule(),
                    record.getAction(), e);
            throw new BizException(ErrorCode.SYSTEM_BUSY, "审计日志写入失败，本次操作已回滚");
        }
    }

    /**
     * 普通操作：等业务事务真正提交后再异步写，避免“业务回滚了、审计却留下”的假记录。
     */
    private void writeAfterCommit(AuditLogRecord record) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditLogWriter.writeAsync(record);
                }
            });
        } else {
            auditLogWriter.writeAsync(record);
        }
    }

    private void writeFailureQuietly(AuditLogRecord record) {
        try {
            auditLogWriter.writeFailureInNewTransaction(record);
        } catch (Exception e) {
            // 失败审计写不进去时只能记本地日志，不能掩盖原始异常
            log.error("写失败审计日志失败 module={} action={}", record.getModule(), record.getAction(), e);
        }
    }

    // ===================== 参数解析 =====================

    private Object findArg(ProceedingJoinPoint joinPoint, String paramName) {
        if (!StringUtils.hasText(paramName)) {
            return null;
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String[] parameterNames = signature.getParameterNames();
        if (parameterNames == null) {
            return null;
        }
        Object[] args = joinPoint.getArgs();
        for (int i = 0; i < parameterNames.length; i++) {
            if (paramName.equals(parameterNames[i])) {
                return args[i];
            }
        }
        log.warn("审计注解的参数名不存在 method={} param={}", signature.getName(), paramName);
        return null;
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(value);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return Long.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String resolveMessage(Throwable e) {
        String message = e.getMessage();
        return StringUtils.hasText(message) ? message : e.getClass().getSimpleName();
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
