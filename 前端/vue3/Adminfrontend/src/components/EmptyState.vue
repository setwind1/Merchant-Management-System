<script setup>
import { ElEmpty } from 'element-plus'

defineProps({
  description: { type: String, default: '暂无数据' },
})
</script>

<template>
  <div class="empty-state">
    <ElEmpty :description="description">
      <slot />
    </ElEmpty>
  </div>
</template>

<style scoped>
.empty-state {
  padding: 24px 0;
}
</style>
