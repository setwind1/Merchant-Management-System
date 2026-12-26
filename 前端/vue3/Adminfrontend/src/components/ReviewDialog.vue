<script setup>
import { computed, ref, watch } from 'vue'

/**
 * 通用“通过 / 驳回”审核弹窗。
 * - 驳回时意见必填（默认），通过时意见可空；
 * - 提交走 submitHandler（异步），成功后关闭并 emit confirmed；
 * - 失败保留弹窗并展示错误信息，便于修正后重试。
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '审核' },
  description: { type: String, default: '' },
  passLabel: { type: String, default: '通过' },
  rejectLabel: { type: String, default: '驳回' },
  passTip: { type: String, default: '' },
  rejectTip: { type: String, default: '' },
  opinionPlaceholder: { type: String, default: '请输入审核意见' },
  maxlength: { type: Number, default: 500 },
  requireRejectOpinion: { type: Boolean, default: true },
  submitHandler: { type: Function, required: true },
})

const emit = defineEmits(['update:modelValue', 'confirmed'])

const pass = ref(true)
const opinion = ref('')
const opinionError = ref('')
const submitError = ref('')
const loading = ref(false)

const activeTip = computed(() => (pass.value ? props.passTip : props.rejectTip))
const opinionRequired = computed(() => !pass.value && props.requireRejectOpinion)

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      pass.value = true
      opinion.value = ''
      opinionError.value = ''
      submitError.value = ''
      loading.value = false
    }
  },
)

function handleVisibleChange(visible) {
  if (!visible && loading.value) return
  emit('update:modelValue', visible)
}

function validate() {
  const text = opinion.value.trim()
  if (opinionRequired.value && !text) {
    opinionError.value = '驳回时必须填写意见'
    return false
  }
  opinionError.value = ''
  return true
}

async function submit() {
  if (loading.value) return
  if (!validate()) return
  loading.value = true
  submitError.value = ''
  try {
    await props.submitHandler({ pass: pass.value, opinion: opinion.value.trim() })
    emit('update:modelValue', false)
    emit('confirmed', { pass: pass.value, opinion: opinion.value.trim() })
  } catch (error) {
    submitError.value = error?.message || '操作失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="520px"
    :close-on-click-modal="!loading"
    :close-on-press-escape="!loading"
    :show-close="!loading"
    append-to-body
    @update:model-value="handleVisibleChange"
  >
    <p v-if="description" class="review-dialog__description">{{ description }}</p>

    <el-alert
      v-if="submitError"
      :title="submitError"
      type="error"
      :closable="false"
      show-icon
      style="margin-bottom: 12px"
    />

    <el-radio-group v-model="pass" :disabled="loading" style="margin-bottom: 12px">
      <el-radio-button :value="true">{{ passLabel }}</el-radio-button>
      <el-radio-button :value="false">{{ rejectLabel }}</el-radio-button>
    </el-radio-group>

    <div v-if="activeTip" class="review-dialog__tip">{{ activeTip }}</div>

    <div class="review-dialog__label">
      {{ pass ? '通过意见（可选）' : '驳回意见' }}
      <span v-if="opinionRequired" class="review-dialog__required">*</span>
    </div>
    <el-input
      v-model="opinion"
      type="textarea"
      :rows="4"
      :maxlength="maxlength"
      show-word-limit
      :placeholder="opinionPlaceholder"
      :disabled="loading"
      @input="opinionError = ''"
    />
    <div v-if="opinionError" class="review-dialog__error">{{ opinionError }}</div>

    <template #footer>
      <el-button :disabled="loading" @click="handleVisibleChange(false)">取消</el-button>
      <el-button
        :type="pass ? 'primary' : 'danger'"
        :loading="loading"
        @click="submit"
      >
        {{ pass ? passLabel : rejectLabel }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.review-dialog__description {
  margin: 0 0 16px;
  line-height: 1.6;
  color: #303133;
  white-space: pre-wrap;
}

.review-dialog__tip {
  margin-bottom: 12px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 13px;
  line-height: 1.6;
  color: #606266;
  white-space: pre-wrap;
}

.review-dialog__label {
  margin-bottom: 8px;
  font-size: 14px;
  color: #606266;
}

.review-dialog__required {
  color: #f56c6c;
  margin-left: 2px;
}

.review-dialog__error {
  margin-top: 4px;
  font-size: 12px;
  color: #f56c6c;
}
</style>
