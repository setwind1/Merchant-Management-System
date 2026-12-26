/**
 * 查询参数整理：未选择的条件不要以空字符串/空值发送给后端。
 */
export function dropEmptyParams(params) {
  if (params === null || params === undefined) return params
  if (typeof params !== 'object' || params instanceof URLSearchParams) return params

  const result = {}
  Object.keys(params).forEach((key) => {
    const value = params[key]
    if (value === undefined || value === null) return
    if (typeof value === 'string' && value === '') return
    result[key] = value
  })
  return result
}
