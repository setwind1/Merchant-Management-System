package team1.merchant.common.audit;

/**
 * 审计日志写入端口。
 *
 * <p>三种写入方式对应两种时机（见 11.5）与失败补偿：</p>
 * <ul>
 *   <li>{@link #writeInTransaction}：敏感操作成功时，加入业务事务，一起提交/回滚；</li>
 *   <li>{@link #writeAsync}：普通操作提交后异步写，失败只记日志；</li>
 *   <li>{@link #writeFailureInNewTransaction}：业务失败时，用独立事务写 FAIL 记录，
 *       保证回滚后审计仍在。</li>
 * </ul>
 */
public interface AuditLogWriter {

    /**
     * 在当前事务内同步写入（没有事务时自动提交）。
     *
     * @throws RuntimeException 写入失败时抛出，调用方（切面）据此让业务回滚
     */
    void writeInTransaction(AuditLogRecord record);

    /**
     * 异步写入，失败只记本地日志，不影响业务。
     */
    void writeAsync(AuditLogRecord record);

    /**
     * 用新事务写入失败审计，使记录在业务回滚后仍然保留。
     */
    void writeFailureInNewTransaction(AuditLogRecord record);
}
