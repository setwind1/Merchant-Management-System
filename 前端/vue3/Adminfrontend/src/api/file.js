import request from './request'

/**
 * 上传文件（multipart/form-data）。
 * 不要手动设置 Content-Type，交给浏览器生成 boundary。
 * 管理端上传任何业务材料一律不传 publicFile。
 */
export function uploadFile(formData, config = {}) {
  return request.post('/api/app/files', formData, config)
}

/**
 * 读取文件二进制（必须登录）。
 * 请求层会返回 Blob；不要直接把 fileId 拼进 <img src>。
 */
export function fetchFileBlob(fileId, config = {}) {
  return request.get(`/api/app/files/${encodeURIComponent(fileId)}/content`, {
    ...config,
    responseType: 'blob',
    raw: true,
  })
}
