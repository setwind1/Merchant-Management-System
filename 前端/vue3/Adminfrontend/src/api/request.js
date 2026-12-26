import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearSession, getToken, UNAUTHORIZED_EVENT } from '@/utils/session'
import { dropEmptyParams } from '@/utils/params'
import { ERROR_CODES } from '@/constants/enums'

/**
 * 管理端统一请求层。
 *
 * 约定：
 * - 成功时直接返回后端统一响应体里的 data（不再取 res.data.data）；
 * - 业务失败也可能 HTTP 200，以 body.code 判断；
 * - 二进制响应（Blob）原样返回；若 Blob 实际是 JSON 错误体，会先解析再统一处理；
 * - 401 / 10002 时只清 session 并派发 admin:unauthorized，由 main.js 负责跳转登录页；
 * - 本文件不引用 Pinia store 与 router，避免循环依赖。
 */
const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  timeout: 15000,
})

function isBlob(value) {
  return typeof Blob !== 'undefined' && value instanceof Blob
}

function isJsonContentType(contentType) {
  const normalized = String(contentType || '').toLowerCase()
  return normalized.includes('application/json') || normalized.includes('+json')
}

function getHeader(headers, name) {
  if (!headers) return ''
  if (typeof headers.get === 'function') {
    const value = headers.get(name)
    if (value !== undefined && value !== null) return value
  }
  if (typeof headers !== 'object') return ''
  const key = Object.keys(headers).find(
    (item) => item.toLowerCase() === name.toLowerCase(),
  )
  return key ? headers[key] : ''
}

function getContentType(headers) {
  return String(getHeader(headers, 'content-type') || '')
}

function getTraceId(body, headers) {
  return (
    (body && typeof body === 'object' && body.traceId) ||
    getHeader(headers, 'x-trace-id') ||
    ''
  )
}

function withTraceId(message, traceId) {
  const text = message || '请求失败'
  return traceId ? `${text}（traceId: ${traceId}）` : text
}

function httpStatusMessage(status) {
  const messages = {
    400: '请求参数不正确',
    401: '登录已失效，请重新登录',
    403: '无权限访问',
    404: '请求的资源不存在',
    405: '请求方式不正确',
    408: '请求超时，请稍后重试',
    429: '操作过于频繁，请稍后再试',
    500: '服务器繁忙，请稍后再试',
    502: '服务暂时不可用',
    503: '服务暂时不可用',
    504: '服务暂时不可用',
  }
  return messages[status] || '请求失败'
}

function createRequestError({ message, code, status, traceId, data }) {
  const error = new Error(withTraceId(message, traceId))
  error.code = code
  error.status = status
  error.traceId = traceId || ''
  error.data = data
  return error
}

function notifyError(message, traceId) {
  ElMessage({
    message: withTraceId(message, traceId),
    type: 'error',
    grouping: true,
    showClose: true,
  })
}

function triggerUnauthorized() {
  clearSession()
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT))
  }
}

async function parseJsonBlob(blob) {
  try {
    const text = await blob.text()
    return text ? JSON.parse(text) : null
  } catch {
    return null
  }
}

function resolveMessage(body, status) {
  if (
    body &&
    typeof body === 'object' &&
    typeof body.message === 'string' &&
    body.message.trim()
  ) {
    return body.message
  }
  if (typeof body === 'string' && body.trim() && !body.trim().startsWith('<')) {
    return body.trim()
  }
  return httpStatusMessage(status)
}

/**
 * 统一处理后端业务失败（body.code != 0）。
 * 401 / 10002 走未授权事件；其他错误在允许时弹出错误提示并 reject。
 */
function rejectWithBody(body, response, config) {
  const status = response?.status
  const headers = response?.headers
  const code = body && typeof body === 'object' ? body.code : undefined
  const traceId = getTraceId(body, headers)
  const message = resolveMessage(body, status)

  if (status === 401 || code === ERROR_CODES.UNAUTHORIZED) {
    // 未授权统一交给 main.js 的监听器跳转登录页，这里不再重复弹提示
    if (!config?.skipUnauthorizedHandler) triggerUnauthorized()
    return Promise.reject(
      createRequestError({
        message: message || '登录已失效，请重新登录',
        code: code ?? ERROR_CODES.UNAUTHORIZED,
        status: status ?? 401,
        traceId,
        data: body,
      }),
    )
  }

  if (!config?.silentError) notifyError(message, traceId)
  return Promise.reject(
    createRequestError({ message, code, status, traceId, data: body }),
  )
}

service.interceptors.request.use((config) => {
  const token = getToken()
  if (token && !config.skipAuth) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  if (config.params !== undefined) {
    config.params = dropEmptyParams(config.params)
  }
  return config
})

service.interceptors.response.use(
  async (response) => {
    const config = response.config || {}
    const payload = response.data

    // 文件内容/CSV 等二进制响应：成功时返回 Blob；JSON 错误体先解析再统一处理
    if (isBlob(payload)) {
      const contentType = getContentType(response.headers) || payload.type || ''
      if (isJsonContentType(contentType)) {
        const body = await parseJsonBlob(payload)
        if (
          body &&
          typeof body === 'object' &&
          Object.prototype.hasOwnProperty.call(body, 'code')
        ) {
          if (body.code === 0) return body.data
          return rejectWithBody(body, response, config)
        }
      }
      return payload
    }

    if (
      payload &&
      typeof payload === 'object' &&
      Object.prototype.hasOwnProperty.call(payload, 'code')
    ) {
      if (payload.code === 0) return payload.data
      return rejectWithBody(payload, response, config)
    }

    const message = '响应格式异常，请稍后重试'
    if (!config.silentError) notifyError(message)
    return Promise.reject(
      createRequestError({ message, status: response.status, data: payload }),
    )
  },
  async (error) => {
    const config = error.config || {}
    const response = error.response

    if (!response) {
      const isTimeout =
        error.code === 'ECONNABORTED' ||
        error.code === 'ETIMEDOUT' ||
        String(error.message || '').toLowerCase().includes('timeout')
      const message = isTimeout
        ? '请求超时，请稍后重试'
        : '网络异常，请检查网络或稍后重试'
      if (!config.silentError) notifyError(message)
      return Promise.reject(
        createRequestError({ message, code: error.code, status: 0 }),
      )
    }

    let body = response.data
    if (isBlob(body)) {
      const contentType = getContentType(response.headers) || body.type || ''
      if (isJsonContentType(contentType)) {
        const parsed = await parseJsonBlob(body)
        if (parsed) body = parsed
      }
    } else if (typeof body === 'string' && body.trim().startsWith('{')) {
      try {
        body = JSON.parse(body)
      } catch {
        // 解析失败则保留原始文本，按 resolveMessage 的兜底逻辑展示
      }
    }

    return rejectWithBody(body, response, config)
  },
)

export default service
