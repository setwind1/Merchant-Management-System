package team1.merchant.admin.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.common.audit.AuditLogRecord;

import java.time.LocalDate;

/**
 * 审计日志查询（5.8；只读，不提供修改与删除入口）。
 */
public interface AuditLogQueryService {

    PageResult<AuditLogRecord> list(String module, String objectType, Long objectId, Long operatorId,
                                    LocalDate start, LocalDate end, int page, int size);
}
