import dayjs from 'dayjs'

export const EMPTY_TEXT = '—'

/**
 * 后端时间是 yyyy-MM-dd HH:mm:ss / yyyy-MM-dd 固定格式，直接按字符串透传即可。
 */
export function formatDateTime(value, pattern = 'YYYY-MM-DD HH:mm:ss') {
  if (value === null || value === undefined || value === '') return EMPTY_TEXT
  const date = dayjs(value)
  if (!date.isValid()) return String(value)
  return date.format(pattern)
}

export function formatDate(value) {
  return formatDateTime(value, 'YYYY-MM-DD')
}

/** 文本兜底显示，避免表格/详情出现空白 */
export function displayText(value, fallback = EMPTY_TEXT) {
  if (value === null || value === undefined || value === '') return fallback
  return String(value)
}

/**
 * 仅用于分页 total、评分、经纬度等数值型字段。
 * 业务 ID 必须保持字符串，禁止调用本函数。
 */
export function toNumber(value) {
  const number = Number(value)
  return Number.isFinite(number) ? number : NaN
}
