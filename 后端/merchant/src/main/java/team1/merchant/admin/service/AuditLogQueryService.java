package team1.merchant.admin.service;

import team1.merchant.common.api.PageResult;
import team1.merchant.common.audit.AuditLogRecord;

import java.io.OutputStream;
import java.time.LocalDate;
import java.util.List;

/**
 * 审计日志查询（5.8；只读，不提供修改与删除入口）。
 */
public interface AuditLogQueryService {

    PageResult<AuditLogRecord> list(String module, String objectType, Long objectId, Long operatorId,
                                    LocalDate start, LocalDate end, int page, int size);

    /**
     * 按同样筛选条件取导出行（最多 10000 条），快照已脱敏、操作人姓名已补齐。
     */
    List<AuditLogRecord> exportRows(String module, String objectType, Long objectId, Long operatorId,
                                    LocalDate start, LocalDate end);

    /**
     * 以 CSV 流式写出审计日志（UTF-8 BOM、字段转义、防公式注入）。
     */
    void writeCsv(OutputStream out, String module, String objectType, Long objectId, Long operatorId,
                  LocalDate start, LocalDate end);
}
