import request from './request'

/** 审计日志列表（AUDIT_LOG，只读） */
export function fetchAuditLogs(params, config = {}) {
  return request.get('/api/admin/audit-logs', { ...config, params })
}

/** 导出审计日志 CSV（敏感，理由必填） */
export function exportAuditLogs(filter, reason, config = {}) {
  return request.get('/api/admin/audit-logs/export', {
    ...config,
    params: { ...filter, reason },
    responseType: 'blob',
    raw: true,
  })
}
