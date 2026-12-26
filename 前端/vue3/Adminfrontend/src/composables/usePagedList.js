import { ref, watch, onMounted } from 'vue'

/**
 * 分页列表通用逻辑：加载、错误态、分页、筛选刷新。
 *
 * @param {(params: object, config: object) => Promise<any>} fetcher 列表接口函数
 * @param {{ size?: number, getParams?: () => object }} options
 *        getParams 返回当前筛选条件（不含 page / size），每次加载时调用
 */
export function usePagedList(fetcher, options = {}) {
  const page = ref(1)
  const size = ref(options.size || 10)
  const total = ref(0)
  const list = ref([])
  const loading = ref(false)
  const error = ref('')
  const loaded = ref(false)

  let requestSeq = 0

  async function load() {
    const seq = ++requestSeq
    loading.value = true
    error.value = ''
    try {
      const params = {
        ...(options.getParams ? options.getParams() : {}),
        page: page.value,
        size: size.value,
      }
      const data = await fetcher(params, { silentError: true })
      if (seq !== requestSeq) return
      list.value = Array.isArray(data?.list) ? data.list : []
      const nextTotal = Number(data?.total)
      total.value = Number.isFinite(nextTotal) ? nextTotal : 0
      loaded.value = true
    } catch (err) {
      if (seq !== requestSeq) return
      list.value = []
      total.value = 0
      loaded.value = true
      error.value = err?.message || '加载失败，请稍后重试'
    } finally {
      if (seq === requestSeq) loading.value = false
    }
  }

  /** 筛选条件变化后调用：重置到第一页并加载（已在第一页则直接加载） */
  function search() {
    if (page.value === 1) {
      load()
    } else {
      page.value = 1
    }
  }

  function setPage(value) {
    if (value === page.value) return
    page.value = value
  }

  function setSize(value) {
    if (value === size.value) return
    size.value = value
    page.value = 1
  }

  watch([page, size], () => {
    load()
  })

  onMounted(load)

  return {
    page,
    size,
    total,
    list,
    loading,
    error,
    loaded,
    load,
    search,
    setPage,
    setSize,
  }
}
