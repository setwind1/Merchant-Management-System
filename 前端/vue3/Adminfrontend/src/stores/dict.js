import { defineStore } from 'pinia'
import { fetchDicts } from '@/api/dict'

export const useDictStore = defineStore('dict', {
  state: () => ({
    // { [type]: { loaded: boolean, items: SysDict[] } }
    dicts: {},
    loading: {},
  }),
  getters: {
    options: (state) => (type) => {
      const items = state.dicts[type]?.items || []
      return items.map((item) => ({
        value: item.dictCode,
        label: item.dictLabel,
      }))
    },
    labelOf: (state) => (type, code) => {
      if (!code) return ''
      const items = state.dicts[type]?.items || []
      const found = items.find((item) => item.dictCode === code)
      return found ? found.dictLabel : code
    },
  },
  actions: {
    async load(type, { force = false } = {}) {
      if (!type) return []
      const cached = this.dicts[type]
      if (!force && cached?.loaded) return cached.items
      if (this.loading[type]) return this.loading[type]

      const task = fetchDicts(type, { silentError: true })
        .then((list) => {
          const items = Array.isArray(list) ? list : []
          this.dicts[type] = { loaded: true, items }
          return items
        })
        .catch((error) => {
          throw error
        })
        .finally(() => {
          delete this.loading[type]
        })
      this.loading[type] = task
      return task
    },
    ensure(type) {
      const cached = this.dicts[type]
      if (cached?.loaded) return Promise.resolve(cached.items)
      return this.load(type)
    },
    clear() {
      this.dicts = {}
      this.loading = {}
    },
  },
})
