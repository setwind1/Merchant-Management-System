import request from './request'

/** 投诉列表（COMPLAINT） */
export function fetchComplaints(params, config = {}) {
  return request.get('/api/admin/complaints', { ...config, params })
}

/** 投诉计数（按类型、商家、时间统计；不含状态条件） */
export function fetchComplaintStats(params, config = {}) {
  return request.get('/api/admin/complaints/stats', { ...config, params })
}

/** 投诉详情（含商家名、用户昵称与处理流水） */
export function fetchComplaintDetail(id, config = {}) {
  return request.get(`/api/admin/complaints/${encodeURIComponent(id)}`, config)
}

/** 投诉关联订单详情；无关联订单时后端返回 40001 */
export function fetchComplaintOrder(id, config = {}) {
  return request.get(`/api/admin/complaints/${encodeURIComponent(id)}/order`, config)
}

/** 受理投诉（仅 WAIT_ACCEPT）；不发站内消息 */
export function acceptComplaint(id, config = {}) {
  return request.post(`/api/admin/complaints/${encodeURIComponent(id)}/accept`, undefined, config)
}

/** 提交处理结果：{ responsibility, measure, handleOpinion }（仅 PROCESSING） */
export function handleComplaint(id, payload, config = {}) {
  return request.post(`/api/admin/complaints/${encodeURIComponent(id)}/handle`, payload, config)
}

/** 申诉复核并关闭投诉：{ opinion }（appealCount > 0 且 status === PROCESSING） */
export function reviewComplaintAppeal(id, payload, config = {}) {
  return request.post(
    `/api/admin/complaints/${encodeURIComponent(id)}/appeal-review`,
    payload,
    config,
  )
}
