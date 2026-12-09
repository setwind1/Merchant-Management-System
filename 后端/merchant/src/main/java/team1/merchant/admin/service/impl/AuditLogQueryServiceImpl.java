package team1.merchant.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.admin.service.AuditLogQueryService;
import team1.merchant.common.api.PageResult;
import team1.merchant.common.audit.AuditLogMapper;
import team1.merchant.common.audit.AuditLogRecord;

import java.time.LocalDate;
import java.util.List;

/**
 * 审计日志查询实现：只读，按时间倒序。
 */
@Service
@RequiredArgsConstructor
public class AuditLogQueryServiceImpl implements AuditLogQueryService {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 100;

    private final AuditLogMapper auditLogMapper;

    @Override
    public PageResult<AuditLogRecord> list(String module, String objectType, Long objectId, Long operatorId,
                                           LocalDate start, LocalDate end, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        Page<AuditLogRecord> result = auditLogMapper.selectPage(new Page<>(pageNo, pageSize),
                new LambdaQueryWrapper<AuditLogRecord>()
                        .eq(StringUtils.hasText(module), AuditLogRecord::getModule, module)
                        .eq(StringUtils.hasText(objectType), AuditLogRecord::getObjectType, objectType)
                        .eq(objectId != null, AuditLogRecord::getObjectId, objectId)
                        .eq(operatorId != null, AuditLogRecord::getOperatorId, operatorId)
                        .ge(start != null, AuditLogRecord::getCreateTime,
                                start == null ? null : start.atStartOfDay())
                        .lt(end != null, AuditLogRecord::getCreateTime,
                                end == null ? null : end.plusDays(1).atStartOfDay())
                        .orderByDesc(AuditLogRecord::getCreateTime));
        List<AuditLogRecord> records = result.getRecords();
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }
}
