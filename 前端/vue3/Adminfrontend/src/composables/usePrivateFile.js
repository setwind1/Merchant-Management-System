import { onBeforeUnmount, ref, watch } from 'vue'
import { fetchFileBlob } from '@/api/file'

/**
 * 按 fileId 读取私有文件，返回可预览的 Blob URL，并在卸载/切换时释放。
 * 页面不要直接把 fileId 拼成 <img src="/api/app/files/...">。
 */
export function usePrivateFile(fileIdRef) {
  const blobUrl = ref('')
  const loading = ref(false)
  const failed = ref(false)
  const error = ref(null)

  let ownedUrl = ''
  let requestSeq = 0

  function release() {
    if (ownedUrl) {
      URL.revokeObjectURL(ownedUrl)
      ownedUrl = ''
    }
    blobUrl.value = ''
  }

  async function load(fileId) {
    const seq = ++requestSeq
    release()
    failed.value = false
    error.value = null

    if (!fileId) {
      loading.value = false
      return
    }

    loading.value = true
    try {
      const blob = await fetchFileBlob(fileId, { silentError: true })
      if (seq !== requestSeq) return
      if (!(blob instanceof Blob)) {
        throw new Error('文件内容格式不正确')
      }
      const url = URL.createObjectURL(blob)
      ownedUrl = url
      blobUrl.value = url
    } catch (err) {
      if (seq !== requestSeq) return
      failed.value = true
      error.value = err
    } finally {
      if (seq === requestSeq) loading.value = false
    }
  }

  function clear() {
    requestSeq += 1
    loading.value = false
    failed.value = false
    error.value = null
    release()
  }

  if (fileIdRef) {
    watch(
      fileIdRef,
      (fileId) => {
        if (fileId) {
          load(fileId)
        } else {
          clear()
        }
      },
      { immediate: true },
    )
  }

  onBeforeUnmount(() => {
    requestSeq += 1
    release()
  })

  return { blobUrl, loading, failed, error, load, release, clear }
}
