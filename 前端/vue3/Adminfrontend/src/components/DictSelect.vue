<script setup>
import { computed, onMounted } from 'vue'
import { useDictStore } from '@/stores/dict'

const props = defineProps({
  type: { type: String, required: true },
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '请选择' },
  clearable: { type: Boolean, default: true },
  disabled: { type: Boolean, default: false },
  width: { type: [String, Number], default: 200 },
})

const emit = defineEmits(['update:modelValue', 'change'])

const dict = useDictStore()
const options = computed(() => dict.options(props.type))

onMounted(() => {
  dict.ensure(props.type).catch(() => {
    // 字典加载失败不阻塞页面；下拉将为空，可在日志中排查
  })
})

function handleChange(value) {
  emit('update:modelValue', value ?? '')
  emit('change', value ?? '')
}
</script>

<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    :clearable="clearable"
    :disabled="disabled"
    :style="{ width: typeof width === 'number' ? `${width}px` : width }"
    filterable
    @update:model-value="handleChange"
  >
    <el-option
      v-for="item in options"
      :key="item.value"
      :label="item.label"
      :value="item.value"
    />
  </el-select>
</template>
