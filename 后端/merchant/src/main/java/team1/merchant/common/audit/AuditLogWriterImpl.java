package team1.merchant.common.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 审计日志写入实现。
 *
 * <p>注意 {@link #writeAsync} 必须经由 Spring 代理调用才会异步执行，
 * 因此切面注入的是 {@link AuditLogWriter} 接口而不是本类。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogWriterImpl implements AuditLogWriter {

    private final AuditLogMapper auditLogMapper;

    @Override
    public void writeInTransaction(AuditLogRecord record) {
        insert(record);
    }

    @Override
    @Async("auditExecutor")
    public void writeAsync(AuditLogRecord record) {
        try {
            insert(record);
        } catch (Exception e) {
            // 普通操作的审计允许丢，但不能影响业务，也不能把异步线程打挂
            log.error("异步写审计日志失败 module={} action={} objectId={}",
                    record.getModule(), record.getAction(), record.getObjectId(), e);
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void writeFailureInNewTransaction(AuditLogRecord record) {
        insert(record);
    }

    private void insert(AuditLogRecord record) {
        if (record.getCreateTime() == null) {
            record.setCreateTime(LocalDateTime.now());
        }
        if (record.getResult() == null) {
            record.setResult("SUCCESS");
        }
        auditLogMapper.insert(record);
    }
}
