import request from './request'

/** 公告列表 */
export function fetchAnnouncements(params, config = {}) {
  return request.get('/api/admin/announcements', { ...config, params })
}

/** 公告详情（含正文） */
export function fetchAnnouncementDetail(id, config = {}) {
  return request.get(`/api/admin/announcements/${encodeURIComponent(id)}`, config)
}

/** 发布公告（body 见文档 8.5.1） */
export function publishAnnouncement(payload, config = {}) {
  return request.post('/api/admin/announcements', payload, config)
}

/** 撤回公告（允许 PUBLISHED / SCHEDULED 且未过期） */
export function withdrawAnnouncement(id, config = {}) {
  return request.post(`/api/admin/announcements/${encodeURIComponent(id)}/withdraw`, undefined, config)
}

/** 公告接收明细（read=true 已读，false 未读，不传全部） */
export function fetchAnnouncementReceivers(id, params, config = {}) {
  return request.get(`/api/admin/announcements/${encodeURIComponent(id)}/receivers`, {
    ...config,
    params,
  })
}

/** 任务列表（仅支持 status 过滤） */
export function fetchTasks(params, config = {}) {
  return request.get('/api/admin/tasks', { ...config, params })
}

/** 任务详情（含要求说明） */
export function fetchTaskDetail(id, config = {}) {
  return request.get(`/api/admin/tasks/${encodeURIComponent(id)}`, config)
}

/** 下发任务（body 见文档 8.5.2） */
export function publishTask(payload, config = {}) {
  return request.post('/api/admin/tasks', payload, config)
}

/** 关闭任务（仅 PUBLISHED 可关闭） */
export function closeTask(id, config = {}) {
  return request.post(`/api/admin/tasks/${encodeURIComponent(id)}/close`, undefined, config)
}

/** 一键催办（只对 WAIT_SUBMIT 接收者发送，返回实际发送条数） */
export function remindTask(id, config = {}) {
  return request.post(`/api/admin/tasks/${encodeURIComponent(id)}/remind`, undefined, config)
}

/** 任务接收情况（分页） */
export function fetchTaskReceivers(taskId, params, config = {}) {
  return request.get(`/api/admin/tasks/${encodeURIComponent(taskId)}/receivers`, {
    ...config,
    params,
  })
}

/** 任务接收详情（含全部提交记录） */
export function fetchTaskReceiverDetail(taskId, receiverId, config = {}) {
  return request.get(
    `/api/admin/tasks/${encodeURIComponent(taskId)}/receivers/${encodeURIComponent(receiverId)}`,
    config,
  )
}

/** 审核任务提交：{ pass, opinion }，只审核最新一次提交 */
export function reviewTaskSubmission(taskId, receiverId, payload, config = {}) {
  return request.post(
    `/api/admin/tasks/${encodeURIComponent(taskId)}/receivers/${encodeURIComponent(receiverId)}/review`,
    payload,
    config,
  )
}
