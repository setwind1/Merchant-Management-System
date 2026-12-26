package team1.merchant.admin.service;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import team1.merchant.common.audit.AuditLogRecord;
import team1.merchant.common.audit.AuditLogWriter;
import team1.merchant.common.util.IpUtils;

import java.time.LocalDateTime;

/**
 * 管理端认证审计写入。
 *
 * <p>登录/登出不使用 {@code @AuditLog}：登录时可能还没有当前身份，切面会把
 * operatorRole 置为 SYSTEM，也无法把尝试登录的账号写入 operatorName。
 * 这里手动构造 {@link AuditLogRecord} 并调用现有 {@link AuditLogWriter}。</p>
 *
 * <p>只记录账号、IP、结果、失败原因；不记录密码、验证码与验证码 ID。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthAuditService {

    private static final String MODULE_AUTH = "AUTH";
    private static final String ACTION_LOGIN = "LOGIN";
    private static final String ACTION_LOGOUT = "LOGOUT";
    private static final String ACTION_CHANGE_PASSWORD = "CHANGE_PASSWORD";
    private static final String OBJECT_TYPE_ADMIN = "ADMIN";
    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_ANONYMOUS = "ANONYMOUS";
    private static final String RESULT_SUCCESS = "SUCCESS";
    private static final String RESULT_FAIL = "FAIL";
    private static final int MAX_NAME_LENGTH = 50;
    private static final int MAX_FAIL_REASON_LENGTH = 255;

    private final AuditLogWriter auditLogWriter;

    /**
     * 登录成功：事务提交后异步写入。
     */
    public void recordLoginSuccess(Long adminId, String username) {
        AuditLogRecord record = baseRecord();
        record.setOperatorId(adminId);
        record.setOperatorName(truncate(username, MAX_NAME_LENGTH));
        record.setOperatorRole(ROLE_ADMIN);
        record.setAction(ACTION_LOGIN);
        record.setObjectId(adminId);
        record.setResult(RESULT_SUCCESS);
        writeAfterCommit(record);
    }

    /**
     * 登录失败：用独立事务写入，保证业务回滚后失败记录仍保留。
     *
     * @param adminId 已定位到的管理员 ID；账号不存在或验证码阶段失败时为 {@code null}
     */
    public void recordLoginFailure(Long adminId, String attemptedUsername, String failReason) {
        AuditLogRecord record = baseRecord();
        record.setOperatorId(adminId);
        record.setOperatorName(truncate(attemptedUsername, MAX_NAME_LENGTH));
        record.setOperatorRole(ROLE_ANONYMOUS);
        record.setAction(ACTION_LOGIN);
        record.setObjectId(adminId);
        record.setResult(RESULT_FAIL);
        record.setFailReason(truncate(failReason, MAX_FAIL_REASON_LENGTH));
        try {
            auditLogWriter.writeFailureInNewTransaction(record);
        } catch (Exception e) {
            // 审计失败不能掩盖原始登录错误，也不影响登录流程
            log.error("写入管理员登录失败审计失败", e);
        }
    }

    public void recordLogout(Long adminId, String username) {
        AuditLogRecord record = baseRecord();
        record.setOperatorId(adminId);
        record.setOperatorName(truncate(username, MAX_NAME_LENGTH));
        record.setOperatorRole(ROLE_ADMIN);
        record.setAction(ACTION_LOGOUT);
        record.setObjectId(adminId);
        record.setResult(RESULT_SUCCESS);
        auditLogWriter.writeAsync(record);
    }

    /**
     * 本人改密：与密码更新处于同一事务（调用方必须在 {@code @Transactional} 方法内调用）。
     */
    public void recordPasswordChanged(Long adminId, String username) {
        AuditLogRecord record = baseRecord();
        record.setOperatorId(adminId);
        record.setOperatorName(truncate(username, MAX_NAME_LENGTH));
        record.setOperatorRole(ROLE_ADMIN);
        record.setAction(ACTION_CHANGE_PASSWORD);
        record.setObjectType(OBJECT_TYPE_ADMIN);
        record.setObjectId(adminId);
        record.setResult(RESULT_SUCCESS);
        auditLogWriter.writeInTransaction(record);
    }

    private AuditLogRecord baseRecord() {
        AuditLogRecord record = new AuditLogRecord();
        record.setModule(MODULE_AUTH);
        record.setObjectType(OBJECT_TYPE_ADMIN);
        record.setIp(truncate(IpUtils.currentIp(), 45));
        record.setCreateTime(LocalDateTime.now());
        return record;
    }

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

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
