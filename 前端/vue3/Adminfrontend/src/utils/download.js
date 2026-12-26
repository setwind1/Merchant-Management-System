/**
 * 把后端返回的 Blob 保存为本地文件。
 * 注意：错误场景下 request 层已经解析 JSON 并 reject，这里只会收到真正的文件 Blob。
 */
export function saveBlob(blob, fileName = 'download') {
  if (!(blob instanceof Blob)) {
    throw new Error('导出内容格式不正确')
  }
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.style.display = 'none'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
