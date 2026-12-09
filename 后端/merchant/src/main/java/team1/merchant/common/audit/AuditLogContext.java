package team1.merchant.common.audit;

import team1.merchant.common.util.JsonUtils;

/**
 * 审计上下文：业务代码在 {@link AuditLog} 标注的方法内显式登记快照与对象 ID。
 *
 * <p>为什么不用反射取实体前后值：Service 方法签名千差万别（可能是 ID、DTO、
 * 实体），反射取快照既脆弱又难读。这里给一个显式的口子，写起来只多一行：</p>
 *
 * <pre>{@code
 * @AuditLog(module = "USER", action = "UPDATE", objectType = "PHONE", sensitive = true,
 *           reasonParam = "reason", objectIdParam = "userId")
 * public void changePhone(Long userId, String phone, String reason) {
 *     AuditLogContext.snapshotBefore(userMapper.selectById(userId));
 *     // ... 业务写库 ...
 *     AuditLogContext.snapshotAfter(userMapper.selectById(userId));
 * }
 * }</pre>
 *
 * <p>快照在调用时立即序列化为 JSON 字符串，避免实体在事务提交后被修改、
 * 或懒加载字段在切面里已不可读。</p>
 */
public final class AuditLogContext {

    private static final ThreadLocal<Snapshot> HOLDER = new ThreadLocal<>();

    private AuditLogContext() {
    }

    public static void snapshotBefore(Object before) {
        snapshot().beforeJson = JsonUtils.toJsonQuietly(before);
    }

    public static void snapshotAfter(Object after) {
        snapshot().afterJson = JsonUtils.toJsonQuietly(after);
    }

    public static void objectId(Long objectId) {
        snapshot().objectId = objectId;
    }

    public static void reason(String reason) {
        snapshot().reason = reason;
    }

    /**
     * 操作人名称快照（可选）。默认只记 ID，列表页要显示“谁操作的”时由业务补名称。
     */
    public static void operatorName(String operatorName) {
        snapshot().operatorName = operatorName;
    }

    public static void clear() {
        HOLDER.remove();
    }

    // ===================== 供切面读取 =====================

    static Snapshot current() {
        return HOLDER.get();
    }

    private static Snapshot snapshot() {
        Snapshot snapshot = HOLDER.get();
        if (snapshot == null) {
            snapshot = new Snapshot();
            HOLDER.set(snapshot);
        }
        return snapshot;
    }

    /**
     * 一次审计记录的可选补充信息，由业务代码填充。
     */
    static final class Snapshot {

        private String beforeJson;
        private String afterJson;
        private Long objectId;
        private String reason;
        private String operatorName;

        String beforeJson() {
            return beforeJson;
        }

        String afterJson() {
            return afterJson;
        }

        Long objectId() {
            return objectId;
        }

        String reason() {
            return reason;
        }

        String operatorName() {
            return operatorName;
        }
    }
}
