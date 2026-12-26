package team1.merchant.common.audit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计日志实体，对应 {@code audit_log}。
 *
 * <p>只追加：不带 {@code deleted} 与 {@code version} 两列，从表结构上杜绝更新
 * （BR-33、D-10）。本实体只由 common 的审计切面写入，admin 模块只读。</p>
 */
@Data
@TableName("audit_log")
public class AuditLogRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 操作人 ID：管理端为 admin.id，小程序端为 account.id。 */
    private Long operatorId;

    /** 操作人名称快照。 */
    private String operatorName;

    /** 操作人角色：ADMIN / USER / MERCHANT / SYSTEM / ANONYMOUS（登录失败时为 ANONYMOUS，仅审计用，不参与认证）。 */
    private String operatorRole;

    /** 操作 IP。 */
    private String ip;

    /** 所属模块：AUTH / MERCHANT_AUDIT / ... / FILE。 */
    private String module;

    /** 操作类型：CREATE / UPDATE / AUDIT / STOP / EXPORT / LOGIN ... */
    private String action;

    /** 对象类型：MERCHANT / COMPLAINT / ... */
    private String objectType;

    /** 对象 ID。 */
    private Long objectId;

    /** 变更前关键字段摘要（JSON 字符串，落库为 json 列）。 */
    private String beforeSnapshot;

    /** 变更后关键字段摘要（JSON 字符串，落库为 json 列）。 */
    private String afterSnapshot;

    /** 操作理由：敏感操作必填。 */
    private String reason;

    /** 操作结果：SUCCESS / FAIL。 */
    private String result;

    /** 失败原因。 */
    private String failReason;

    /** 操作时间。 */
    private LocalDateTime createTime;
}
