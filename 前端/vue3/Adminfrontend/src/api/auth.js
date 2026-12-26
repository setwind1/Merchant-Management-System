import request from './request'

/** 获取图形验证码（匿名） */
export function fetchCaptcha() {
  return request.get('/api/admin/auth/captcha', {
    skipAuth: true,
    silentError: true,
  })
}

/** 管理员登录（匿名）；失败由登录页按错误码处理 */
export function loginAdmin(payload) {
  return request.post('/api/admin/auth/login', payload, {
    skipAuth: true,
    silentError: true,
  })
}

/** 退出登录（无论接口成败，调用方都清理本地登录态） */
export function logoutAdmin() {
  return request.post('/api/admin/auth/logout', undefined, {
    silentError: true,
    skipUnauthorizedHandler: true,
  })
}

/** 修改自身密码；成功后后端使该管理员所有旧令牌失效 */
export function changeAdminPassword(payload) {
  return request.put('/api/admin/auth/password', payload, {
    silentError: true,
  })
}
