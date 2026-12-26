<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Upload, Delete } from '@element-plus/icons-vue'
import PrivateImage from '@/components/PrivateImage.vue'
import {
  checkUploadFile,
  uploadPrivateFile,
  ALLOWED_UPLOAD_EXTENSIONS,
} from '@/composables/useFileUpload'

/**
 * 私有材料上传（图片）选择器。
 * - v-model 为 fileId 字符串数组；
 * - 上传前校验格式与 5MB 上限，上传成功后追加 fileId；
 * - 预览走 PrivateImage（带鉴权读取），不拼接静态地址。
 */
const IMAGE_EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp', 'gif']

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  bizType: { type: String, required: true },
  max: { type: Number, default: 9 },
  disabled: { type: Boolean, default: false },
  size: { type: Number, default: 84 },
  hint: { type: String, default: '支持 jpg / jpeg / png / webp / gif，单个文件不超过 5MB' },
})

const emit = defineEmits(['update:modelValue'])

const uploading = ref(false)
const ids = computed(() => (Array.isArray(props.modelValue) ? props.modelValue : []))
const full = computed(() => ids.value.length >= props.max)

void ALLOWED_UPLOAD_EXTENSIONS

function beforeUpload(file) {
  if (props.disabled) return false
  if (ids.value.length >= props.max) {
    ElMessage.warning(`最多上传 ${props.max} 张图片`)
    return false
  }
  const message = checkUploadFile(file, IMAGE_EXTENSIONS)
  if (message) {
    ElMessage.error(message)
    return false
  }
  return true
}

async function handleUpload(options) {
  if (!beforeUpload(options.file)) {
    options.onError?.(new Error('文件校验未通过'))
    return
  }
  uploading.value = true
  try {
    const fileId = await uploadPrivateFile(options.file, props.bizType)
    emit('update:modelValue', [...ids.value, fileId])
    ElMessage.success('上传成功')
    options.onSuccess?.({ fileId })
  } catch (error) {
    ElMessage.error(error?.message || '上传失败，请重试')
    options.onError?.(error)
  } finally {
    uploading.value = false
  }
}

function remove(fileId) {
  if (props.disabled) return
  emit(
    'update:modelValue',
    ids.value.filter((item) => item !== fileId),
  )
}
</script>

<template>
  <div class="file-uploader">
    <div v-for="fileId in ids" :key="fileId" class="file-uploader__item">
      <PrivateImage :file-id="fileId" :width="size" :height="size" />
      <el-button
        v-if="!disabled"
        class="file-uploader__remove"
        type="danger"
        circle
        size="small"
        :icon="Delete"
        @click="remove(fileId)"
      />
    </div>

    <el-upload
      v-if="!disabled"
      class="file-uploader__trigger"
      :show-file-list="false"
      :multiple="true"
      :http-request="handleUpload"
      :before-upload="beforeUpload"
      :disabled="uploading || full"
      accept=".jpg,.jpeg,.png,.webp,.gif"
    >
      <div class="file-uploader__add" :style="{ width: `${size}px`, height: `${size}px` }">
        <el-icon><Upload /></el-icon>
        <span>{{ full ? '已达上限' : uploading ? '上传中' : '上传图片' }}</span>
      </div>
    </el-upload>
  </div>
  <div class="file-uploader__hint">
    {{ hint }}（{{ ids.length }}/{{ max }}）
  </div>
</template>

<style scoped>
.file-uploader {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.file-uploader__item {
  position: relative;
}

.file-uploader__remove {
  position: absolute;
  top: -8px;
  right: -8px;
}

.file-uploader__add {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: 1px dashed #c0c4cc;
  border-radius: 4px;
  color: #909399;
  font-size: 12px;
  cursor: pointer;
  background: #fafafa;
}

.file-uploader__add:hover {
  border-color: #409eff;
  color: #409eff;
}

.file-uploader__hint {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}
</style>
