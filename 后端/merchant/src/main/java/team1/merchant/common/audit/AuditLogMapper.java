package team1.merchant.common.audit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审计日志 Mapper：只有 insert 与查询，没有 update/delete。
 *
 * <p>{@code audit_log} 按“谁写谁负责”归 common（4.3），admin 模块通过本 Mapper
 * 或 admin 自己的查询 Service 只读访问。</p>
 */
@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLogRecord> {
}
