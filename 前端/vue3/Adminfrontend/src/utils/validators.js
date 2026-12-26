export const PHONE_PATTERN = /^1[3-9]\d{9}$/

export function isValidPhone(value) {
  return PHONE_PATTERN.test(String(value ?? ''))
}

/**
 * 管理员密码规则（与后端 AdminPasswordPolicy 对齐）：
 * 8-64 位 ASCII 可见字符（不含空格），至少含一个字母和一个数字。
 * @returns {string} 合法返回空字符串，否则返回错误提示
 */
export function validateAdminPassword(password, oldPassword = '') {
  if (typeof password !== 'string' || password.length === 0) return '请输入密码'
  if (password.length < 8 || password.length > 64) return '密码长度需为 8–64 位'
  if (!/^[\x21-\x7E]+$/.test(password)) return '密码只能包含 ASCII 可见字符，不能有空格'
  if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) return '密码必须同时包含字母和数字'
  if (oldPassword && password === oldPassword) return '新密码不能与原密码相同'
  return ''
}
