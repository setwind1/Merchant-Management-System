/**
 * 审计快照展示工具：
 * 后端在写入与查询时已对敏感字段做掩码；这里再做一层展示层兜底掩码，
 * 防止历史数据或异常数据把明文直接呈现给管理员。
 */
const SENSITIVE_KEYS = new Set([
  'contactPhone',
  'phone',
  'idCard',
  'idCardCipher',
  'phoneCipher',
  'phoneHash',
  'passwordHash',
  'tokenVersion',
  'openid',
  'unionid',
])

function maskValue(text) {
  const value = String(text ?? '')
  if (!value) return value
  if (value.startsWith('******')) return value
  if (value.length <= 4) return '******'
  return `******${value.slice(-4)}`
}

function maskDeep(value) {
  if (Array.isArray(value)) return value.map((item) => maskDeep(item))
  if (value && typeof value === 'object') {
    const result = {}
    Object.keys(value).forEach((key) => {
      const entry = value[key]
      if (SENSITIVE_KEYS.has(key) && entry !== null && entry !== undefined) {
        result[key] = maskValue(entry)
      } else {
        result[key] = maskDeep(entry)
      }
    })
    return result
  }
  return value
}

/**
 * 将快照 JSON 字符串解析并格式化。
 * 解析失败时保留原文显示（valid=false），不抛异常。
 * @returns {{ empty: boolean, valid: boolean, text: string }}
 */
export function formatSnapshot(raw) {
  if (raw === null || raw === undefined || raw === '') {
    return { empty: true, valid: true, text: '' }
  }
  try {
    const parsed = JSON.parse(raw)
    const masked = maskDeep(parsed)
    return { empty: false, valid: true, text: JSON.stringify(masked, null, 2) }
  } catch {
    return { empty: false, valid: false, text: String(raw) }
  }
}
