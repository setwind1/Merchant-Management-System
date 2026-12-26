package team1.merchant.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.admin.service.AdminNameService;
import team1.merchant.admin.service.AuditLogQueryService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.audit.AuditLogMapper;
import team1.merchant.common.audit.AuditLogRecord;
import team1.merchant.common.audit.AuditSnapshotMasker;
import team1.merchant.common.util.CsvExporter;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 审计日志查询实现：只读，按时间倒序。
 *
 * <p>查询时补齐管理员姓名（按 operatorId 联查 admin，operatorName 为空时使用），
 * 并对历史快照再脱敏一次，兼容此前写入的明文快照。</p>
 */
@Service
@RequiredArgsConstructor
public class AuditLogQueryServiceImpl implements AuditLogQueryService {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;
    private static final int EXPORT_LIMIT = 10000;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AuditLogMapper auditLogMapper;
    private final AdminNameService adminNameService;
    private final AuditSnapshotMasker auditSnapshotMasker;

    @Override
    public PageResult<AuditLogRecord> list(String module, String objectType, Long objectId, Long operatorId,
                                           LocalDate start, LocalDate end, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<AuditLogRecord> result = auditLogMapper.selectPage(new Page<>(pageNo, pageSize),
                filter(module, objectType, objectId, operatorId, start, end)
                        .orderByDesc(AuditLogRecord::getCreateTime));
        List<AuditLogRecord> records = result.getRecords();
        enrich(records);
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public List<AuditLogRecord> exportRows(String module, String objectType, Long objectId, Long operatorId,
                                           LocalDate start, LocalDate end) {
        List<AuditLogRecord> records = auditLogMapper.selectList(
                filter(module, objectType, objectId, operatorId, start, end)
                        .orderByDesc(AuditLogRecord::getCreateTime)
                        .last("limit " + EXPORT_LIMIT));
        enrich(records);
        return records;
    }

    @Override
    public void writeCsv(OutputStream out, String module, String objectType, Long objectId, Long operatorId,
                         LocalDate start, LocalDate end) {
        List<AuditLogRecord> records = exportRows(module, objectType, objectId, operatorId, start, end);
        try {
            CsvExporter csv = new CsvExporter(out);
            csv.header("时间", "操作人ID", "操作人", "操作人角色", "IP", "模块", "动作", "对象类型", "对象ID",
                    "结果", "失败原因", "操作理由", "变更前快照", "变更后快照");
            for (AuditLogRecord record : records) {
                csv.row(record.getCreateTime() == null ? null : record.getCreateTime().format(TIME_FORMAT),
                        record.getOperatorId() == null ? null : String.valueOf(record.getOperatorId()),
                        record.getOperatorName(),
                        record.getOperatorRole(),
                        record.getIp(),
                        record.getModule(),
                        record.getAction(),
                        record.getObjectType(),
                        record.getObjectId() == null ? null : String.valueOf(record.getObjectId()),
                        record.getResult(),
                        record.getFailReason(),
                        record.getReason(),
                        record.getBeforeSnapshot(),
                        record.getAfterSnapshot());
            }
            csv.flush();
        } catch (IOException e) {
            throw new IllegalStateException("导出审计日志失败", e);
        }
    }

    private LambdaQueryWrapper<AuditLogRecord> filter(String module, String objectType, Long objectId,
                                                      Long operatorId, LocalDate start, LocalDate end) {
        return new LambdaQueryWrapper<AuditLogRecord>()
                .eq(StringUtils.hasText(module), AuditLogRecord::getModule, module)
                .eq(StringUtils.hasText(objectType), AuditLogRecord::getObjectType, objectType)
                .eq(objectId != null, AuditLogRecord::getObjectId, objectId)
                .eq(operatorId != null, AuditLogRecord::getOperatorId, operatorId)
                .ge(start != null, AuditLogRecord::getCreateTime,
                        start == null ? null : start.atStartOfDay())
                .lt(end != null, AuditLogRecord::getCreateTime,
                        end == null ? null : end.plusDays(1).atStartOfDay());
    }

    private void enrich(List<AuditLogRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> operatorIds = records.stream()
                .filter(record -> !StringUtils.hasText(record.getOperatorName()))
                .map(AuditLogRecord::getOperatorId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        var names = adminNameService.adminNames(operatorIds);
        for (AuditLogRecord record : records) {
            if (!StringUtils.hasText(record.getOperatorName()) && record.getOperatorId() != null) {
                record.setOperatorName(names.get(record.getOperatorId()));
            }
            auditSnapshotMasker.mask(record);
        }
    }

    /**
     * CSV 字段转义已迁移到 {@link team1.merchant.common.util.CsvExporter}。
     */
}
