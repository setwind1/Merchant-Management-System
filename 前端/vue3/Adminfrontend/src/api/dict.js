import request from './request'

/** 字典列表（只读）：type=MERCHANT_CATEGORY / BUSINESS_AREA */
export function fetchDicts(type, config = {}) {
  return request.get('/api/admin/dicts', {
    ...config,
    params: { type },
  })
}
