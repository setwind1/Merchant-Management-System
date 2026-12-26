import { uploadFile } from '@/api/file'

/**
 * 私有材料上传按钮的核心逻辑：一次选多个文件，逐个上传，返回 fileId 字符串数组。
 * 约束与后端 file 配置一致：单文件 ≤5MB，允许 jpg/jpeg/png/webp/gif/pdf。
 * 管理端上传业务材料一律不传 publicFile。
 */
export const ALLOWED_UPLOAD_EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp', 'gif', 'pdf']
export const MAX_UPLOAD_SIZE = 5 * 1024 * 1024

export function checkUploadFile(file, allowedExtensions = ALLOWED_UPLOAD_EXTENSIONS) {
  const name = String(file?.name || '')
  const extension = name.includes('.') ? name.split('.').pop().toLowerCase() : ''
  if (!allowedExtensions.includes(extension)) {
    return `仅支持 ${allowedExtensions.join(' / ')} 文件`
  }
  if (file.size > MAX_UPLOAD_SIZE) {
    return '单个文件不能超过 5MB'
  }
  return ''
}

export async function uploadPrivateFile(file, bizType) {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('bizType', bizType)
  const data = await uploadFile(formData, { silentError: true })
  if (!data || data.fileId === null || data.fileId === undefined || data.fileId === '') {
    throw new Error('上传响应缺少 fileId')
  }
  return String(data.fileId)
}
