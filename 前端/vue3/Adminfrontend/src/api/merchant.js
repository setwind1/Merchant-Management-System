import request from './request'

// ===================== 商家审核（MERCHANT_AUDIT） =====================

/** 待审核商家列表（按提交时间升序，超过 48 小时标红） */
export function fetchPendingApplications(params, config = {}) {
  return request.get('/api/admin/merchants/pending', { ...config, params })
}

/** 申请详情（按该申请版本快照返回资料、资质与逐项审核结果） */
export function fetchApplicationDetail(applicationId, config = {}) {
  return request.get(
    `/api/admin/merchants/applications/${encodeURIComponent(applicationId)}`,
    config,
  )
}

/** 某商家历次申请版本（倒序） */
export function fetchApplicationHistory(merchantId, config = {}) {
  return request.get(
    `/api/admin/merchants/${encodeURIComponent(merchantId)}/applications`,
    config,
  )
}

/** 逐项审核：items 为 { itemId, result, opinion } 数组 */
export function auditApplication(applicationId, payload, config = {}) {
  return request.post(
    `/api/admin/merchants/applications/${encodeURIComponent(applicationId)}/audit`,
    payload,
    config,
  )
}

// ===================== 商家档案（MERCHANT_PROFILE） =====================

/** 商家档案列表 */
export function fetchMerchants(params, config = {}) {
  return request.get('/api/admin/merchants', { ...config, params })
}

/** 商家档案详情（含资质/审核历史/变更记录） */
export function fetchMerchantDetail(id, config = {}) {
  return request.get(`/api/admin/merchants/${encodeURIComponent(id)}`, config)
}

/** 停用商家（仅 OPEN / RESTING / PAUSED，理由必填 ≤255）；停用会通知商家 */
export function disableMerchant(id, reason, config = {}) {
  return request.post(
    `/api/admin/merchants/${encodeURIComponent(id)}/disable`,
    { reason },
    config,
  )
}

/** 恢复商家（仅 DISABLED，恢复后为 RESTING；不发通知） */
export function enableMerchant(id, config = {}) {
  return request.post(`/api/admin/merchants/${encodeURIComponent(id)}/enable`, undefined, config)
}

/** 修正位置：{ lng, lat, address, stallMark, reason } */
export function updateMerchantLocation(id, payload, config = {}) {
  return request.put(
    `/api/admin/merchants/${encodeURIComponent(id)}/location`,
    payload,
    config,
  )
}
