<script setup>
import { computed, toRef } from 'vue'
import { Loading, Picture, WarningFilled } from '@element-plus/icons-vue'
import { usePrivateFile } from '@/composables/usePrivateFile'

const props = defineProps({
  fileId: { type: [String, Number], default: '' },
  width: { type: [String, Number], default: 96 },
  height: { type: [String, Number], default: 96 },
  borderRadius: { type: [String, Number], default: 4 },
  alt: { type: String, default: '图片' },
  preview: { type: Boolean, default: true },
})

function toCssSize(value) {
  return typeof value === 'number' ? `${value}px` : value
}

const boxStyle = computed(() => ({
  width: toCssSize(props.width),
  height: toCssSize(props.height),
  borderRadius: toCssSize(props.borderRadius),
}))

const fileIdRef = toRef(props, 'fileId')
const { blobUrl, loading, failed, error } = usePrivateFile(fileIdRef)

const errorTitle = computed(() =>
  error.value?.message ? `图片加载失败：${error.value.message}` : '图片加载失败',
)
</script>

<template>
  <div class="private-image" :style="boxStyle">
    <el-image
      v-if="blobUrl"
      class="private-image__img"
      :src="blobUrl"
      :alt="alt"
      fit="cover"
      :preview-src-list="preview ? [blobUrl] : []"
      preview-teleported
      hide-on-click-modal
    />
    <div v-else-if="loading" class="private-image__state">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>加载中</span>
    </div>
    <div
      v-else-if="failed"
      class="private-image__state private-image__state--error"
      :title="errorTitle"
    >
      <el-icon><WarningFilled /></el-icon>
      <span>加载失败</span>
    </div>
    <div v-else class="private-image__state">
      <el-icon><Picture /></el-icon>
      <span>暂无图片</span>
    </div>
  </div>
</template>

<style scoped>
.private-image {
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
  background: #f5f7fa;
  border: 1px solid #ebeef5;
}

.private-image__img {
  width: 100%;
  height: 100%;
  display: block;
}

.private-image__state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  font-size: 12px;
  line-height: 1.4;
  color: #909399;
  padding: 4px;
  text-align: center;
}

.private-image__state--error {
  color: #f56c6c;
}
</style>
