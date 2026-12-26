<script setup>
import { computed } from 'vue'
import { ElTag } from 'element-plus'
import { displayText } from '@/utils/format'

const props = defineProps({
  value: { type: String, default: '' },
  map: { type: Object, required: true },
  type: { type: String, default: '' },
  typeMap: { type: Object, default: null },
  effect: { type: String, default: 'light' },
})

const label = computed(() => props.map?.[props.value] ?? displayText(props.value))
const tagType = computed(() => props.typeMap?.[props.value] || props.type || 'info')
</script>

<template>
  <ElTag :type="tagType" :effect="effect" disable-transitions>
    {{ label }}
  </ElTag>
</template>
