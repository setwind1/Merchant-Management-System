/**
 * 复制文本到剪贴板，优先使用 Clipboard API，失败时回退到临时 textarea。
 * 仅在用户交互事件中调用。
 */
export async function copyText(text) {
  const value = String(text ?? '')
  if (!value) return false

  if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
    try {
      await navigator.clipboard.writeText(value)
      return true
    } catch {
      // 继续尝试回退方案
    }
  }

  try {
    const textarea = document.createElement('textarea')
    textarea.value = value
    textarea.setAttribute('readonly', 'readonly')
    textarea.style.position = 'fixed'
    textarea.style.top = '-1000px'
    textarea.style.opacity = '0'
    document.body.appendChild(textarea)
    textarea.select()
    const ok = document.execCommand('copy')
    if (typeof document !== 'undefined') document.body.removeChild(textarea)
    return ok
  } catch {
    return false
  }
}
