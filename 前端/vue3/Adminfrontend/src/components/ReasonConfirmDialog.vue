<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '请确认操作' },
  message: { type: String, default: '' },
  confirmText: { type: String, default: '确定' },
  cancelText: { type: String, default: '取消' },
  danger: { type: Boolean, default: false },
  reasonLabel: { type: String, default: '操作理由' },
  reasonPlaceholder: { type: String, default: '请输入操作理由' },
  maxlength: { type: Number, default: 255 },
  requireReason: { type: Boolean, default: true },
  loading: { type: Boolean, default: false },
  /**
   * 可选异步提交函数，返回 Promise。
   * 传入后由组件负责 loading、成功关闭并 emit confirmed、失败保留弹窗。
   * 不传时仅 emit confirmed(reason)，由父组件自行提交并控制开关。
   */
  submitHandler: { type: Function, default: null },
})

const emit = defineEmits(['update:modelValue', 'confirmed', 'cancel'])

const reason = ref('')
const reasonError = ref('')
const submitError = ref('')
const innerLoading = ref(false)

const loadingState = computed(() => props.loading || innerLoading.value)

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      reason.value = ''
      reasonError.value = ''
      submitError.value = ''
      innerLoading.value = false
    }
  },
)

function handleVisibleChange(visible) {
  if (!visible && loadingState.value) return
  if (!visible) submitError.value = ''
  emit('update:modelValue', visible)
}

function handleCancel() {
  if (loadingState.value) return
  emit('update:modelValue', false)
  emit('cancel')
}

async function handleConfirm() {
  if (loadingState.value) return

  const text = reason.value.trim()
  if (props.requireReason && !text) {
    reasonError.value = '请填写操作理由'
    return
  }
  reasonError.value = ''
  submitError.value = ''

  if (!props.submitHandler) {
    emit('confirmed', text)
    return
  }

  innerLoading.value = true
  try {
    await props.submitHandler(text)
    emit('update:modelValue', false)
    emit('confirmed', text)
  } catch (error) {
    submitError.value = error?.message || '操作失败，请稍后重试'
  } finally {
    innerLoading.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="500px"
    :close-on-click-modal="!loadingState"
    :close-on-press-escape="!loadingState"
    :show-close="!loadingState"
    append-to-body
    @update:model-value="handleVisibleChange"
  >
    <p v-if="message" class="reason-confirm__message">{{ message }}</p>

    <el-alert
      v-if="submitError"
      :title="submitError"
      type="error"
      :closable="false"
      show-icon
      class="reason-confirm__alert"
    />

    <template v-if="requireReason">
      <div class="reason-confirm__label">{{ reasonLabel }}</div>
      <el-input
        v-model="reason"
        type="textarea"
        :rows="3"
        :maxlength="maxlength"
        show-word-limit
        :placeholder="reasonPlaceholder"
        :disabled="loadingState"
        @input="reasonError = ''"
      />
      <div v-if="reasonError" class="reason-confirm__error">{{ reasonError }}</div>
    </template>

    <template #footer>
      <el-button :disabled="loadingState" @click="handleCancel">
        {{ cancelText }}
      </el-button>
      <el-button
        :type="danger ? 'danger' : 'primary'"
        :loading="loadingState"
        :disabled="requireReason && !reason.trim()"
        @click="handleConfirm"
      >
        {{ confirmText }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.reason-confirm__message {
  margin: 0 0 16px;
  line-height: 1.6;
  color: #303133;
  white-space: pre-wrap;
}

.reason-confirm__alert {
  margin-bottom: 12px;
}

.reason-confirm__label {
  margin-bottom: 8px;
  font-size: 14px;
  color: #606266;
}

.reason-confirm__error {
  margin-top: 4px;
  font-size: 12px;
  color: #f56c6c;
}
</style>
