<script setup>
import { ref } from 'vue'
import { fetchMerchants } from '@/api/merchant'
import { displayText } from '@/utils/format'

/**
 * 商家多选（远程搜索摊位名称）。
 * 注意：/api/admin/merchants 需要 MERCHANT_PROFILE 模块权限，
 * 仅持有 ANNOUNCEMENT_TASK / INSPECTION 的管理员无法调用；此时父页面会提示改用其他范围。
 */
const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  placeholder: { type: String, default: '搜索摊位名称选择商家' },
  disabled: { type: Boolean, default: false },
  width: { type: [String, Number], default: 420 },
  clearable: { type: Boolean, default: true },
})

const emit = defineEmits(['update:modelValue'])

const options = ref([])
const loading = ref(false)
const loaded = ref(false)

async function search(keyword) {
  loading.value = true
  try {
    const data = await fetchMerchants(
      { keyword: keyword ? keyword.trim() : undefined, page: 1, size: 20 },
      { silentError: true },
    )
    const list = Array.isArray(data?.list) ? data.list : []
    options.value = list.map((item) => ({
      value: String(item.id),
      label: item.shopName ? `${item.shopName}（${item.id}）` : `商家 #${item.id}`,
    }))
    loaded.value = true
  } catch {
    // 搜索失败不弹出重复错误；由父页面根据权限提示处理
    if (!loaded.value) options.value = []
  } finally {
    loading.value = false
  }
}

function handleChange(value) {
  emit('update:modelValue', Array.isArray(value) ? value : [])
}

void displayText
</script>

<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    :disabled="disabled"
    :clearable="clearable"
    filterable
    remote
    multiple
    collapse-tags
    collapse-tags-tooltip
    :max-collapse-tags="2"
    remote-show-suffix
    :remote-method="search"
    :loading="loading"
    :style="{ width: typeof width === 'number' ? `${width}px` : width }"
    @update:model-value="handleChange"
    @focus="!loaded && search('')"
  >
    <el-option
      v-for="item in options"
      :key="item.value"
      :label="item.label"
      :value="item.value"
    />
  </el-select>
</template>
