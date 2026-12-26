import dayjs from 'dayjs'

export const DATETIME_FORMAT = 'YYYY-MM-DD HH:mm:ss'
export const DATE_FORMAT = 'YYYY-MM-DD'

/** 日期格式化到字符串（dayjs 对象、时间戳均可） */
export function formatDateValue(value, pattern = DATE_FORMAT) {
  if (!value) return ''
  const date = dayjs(value)
  return date.isValid() ? date.format(pattern) : ''
}

/** 日期时间格式化到字符串（用于提交给后端的 yyyy-MM-dd HH:mm:ss） */
export function formatDateTimeValue(value) {
  return formatDateValue(value, DATETIME_FORMAT)
}

/**
 * 提取本地 yyyy-MM-dd（不直接用 toISOString，避免时区换算导致日期偏一天）。
 */
export function todayDateString(date = new Date()) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}
