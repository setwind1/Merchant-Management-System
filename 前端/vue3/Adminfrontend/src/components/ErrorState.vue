<script setup>
defineProps({
  title: { type: String, default: '加载失败' },
  message: { type: String, default: '' },
  retryText: { type: String, default: '重试' },
})

defineEmits(['retry'])
</script>

<template>
  <div class="error-state">
    <el-result icon="error" :title="title" :sub-title="message || undefined">
      <template #extra>
        <slot>
          <el-button type="primary" @click="$emit('retry')">
            {{ retryText }}
          </el-button>
        </slot>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.error-state {
  padding: 16px 0;
}
</style>
