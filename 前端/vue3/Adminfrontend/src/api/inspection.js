import request from './request'

/** 巡检模板列表（INSPECTION，无分页） */
export function fetchInspectionTemplates(config = {}) {
  return request.get('/api/admin/inspection-templates', config)
}

/** 模板巡检项（按 sortNo 升序） */
export function fetchInspectionTemplateItems(templateId, config = {}) {
  return request.get(
    `/api/admin/inspection-templates/${encodeURIComponent(templateId)}/items`,
    config,
  )
}

/** 新增巡检模板：{ name, remark, items: [{ itemName, standard, sortNo }] } */
export function createInspectionTemplate(payload, config = {}) {
  return request.post('/api/admin/inspection-templates', payload, config)
}

/** 修改巡检模板（注意：整组替换巡检项，必须提交完整 items） */
export function updateInspectionTemplate(templateId, payload, config = {}) {
  return request.post(
    `/api/admin/inspection-templates/${encodeURIComponent(templateId)}`,
    payload,
    config,
  )
}

/** 巡检计划列表；date 格式 yyyy-MM-dd，不传返回全部 */
export function fetchInspectionPlans(params, config = {}) {
  return request.get('/api/admin/inspection-plans', { ...config, params })
}

/** 生成巡检计划：{ planDate, merchantIds, templateId, inspectorId, weeks }；返回新增条数 */
export function generateInspectionPlans(payload, config = {}) {
  return request.post('/api/admin/inspection-plans', payload, config)
}

/** 提交巡检记录：{ planId, merchantId, score, remark, items }；返回记录 ID */
export function submitInspectionRecord(payload, config = {}) {
  return request.post('/api/admin/inspection-records', payload, config)
}

/** 巡检记录列表（按巡检时间倒序） */
export function fetchInspectionRecords(params, config = {}) {
  return request.get('/api/admin/inspection-records', { ...config, params })
}

/** 巡检记录详情 */
export function fetchInspectionRecordDetail(id, config = {}) {
  return request.get(`/api/admin/inspection-records/${encodeURIComponent(id)}`, config)
}

/** 整改任务列表（只含最近一次提交 latestSubmission） */
export function fetchRectifications(params, config = {}) {
  return request.get('/api/admin/rectifications', { ...config, params })
}

/** 整改任务详情（含全部提交记录） */
export function fetchRectificationDetail(id, config = {}) {
  return request.get(`/api/admin/rectifications/${encodeURIComponent(id)}`, config)
}

/** 复核整改：{ pass, opinion }；pass=false 时 opinion 必填 */
export function reviewRectification(id, payload, config = {}) {
  return request.post(
    `/api/admin/rectifications/${encodeURIComponent(id)}/review`,
    payload,
    config,
  )
}
