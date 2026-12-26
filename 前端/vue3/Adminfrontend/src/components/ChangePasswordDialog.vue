<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { ERROR_CODES } from '@/constants/enums'
import { validateAdminPassword } from '@/utils/validators'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'success'])

const auth = useAuthStore()
const formRef = ref(null)
const submitting = ref(false)
const submitError = ref('')
const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

function validateNewPassword(rule, value, callback) {
  const message = validateAdminPassword(value, form.oldPassword)
  if (message) callback(new Error(message))
  else callback()
}

function validateConfirmPassword(rule, value, callback) {
  if (!value) {
    callback(new Error('请再次输入新密码'))
  } else if (value !== form.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  oldPassword: [
    { required: true, message: '请输入原密码', trigger: 'blur' },
    { max: 64, message: '原密码不能超过 64 个字符', trigger: 'blur' },
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { validator: validateNewPassword, trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' },
  ],
}

watch(form, () => {
  if (submitError.value) submitError.value = ''
})

watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      submitError.value = ''
      formRef.value?.clearValidate()
    }
  },
)

function resetForm() {
  form.oldPassword = ''
  form.newPassword = ''
  form.confirmPassword = ''
  submitError.value = ''
  formRef.value?.clearValidate()
}

function handleVisibleChange(visible) {
  if (submitting.value && !visible) return
  emit('update:modelValue', visible)
}

function handleCancel() {
  if (submitting.value) return
  emit('update:modelValue', false)
}

function handleClosed() {
  if (!submitting.value) resetForm()
}

async function handleSubmit() {
  if (submitting.value) return

  const valid = await formRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  submitting.value = true
  submitError.value = ''

  try {
    await ElMessageBox.confirm(
      '修改密码后需要重新登录，确定继续修改吗？',
      '修改密码',
      {
        type: 'warning',
        confirmButtonText: '确定修改',
        cancelButtonText: '取消',
      },
    )
  } catch {
    submitting.value = false
    return
  }

  try {
    await auth.changePassword(form.oldPassword, form.newPassword)
    ElMessage.success('密码修改成功，请重新登录')
    submitting.value = false
    emit('update:modelValue', false)
    emit('success')
  } catch (error) {
    submitting.value = false
    if (error?.code === ERROR_CODES.OLD_PASSWORD_INCORRECT) {
      submitError.value = error.message || '原密码不正确'
    } else if (
      error?.status === 401 ||
      error?.code === ERROR_CODES.UNAUTHORIZED
    ) {
      // 请求层会派发未授权事件并跳转登录页，这里不重复提示
    } else {
      submitError.value = error?.message || '修改失败，请稍后重试'
    }
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="修改密码"
    width="460px"
    :close-on-click-modal="false"
    :close-on-press-escape="!submitting"
    :show-close="!submitting"
    append-to-body
    @update:model-value="handleVisibleChange"
    @closed="handleClosed"
  >
    <el-alert
      v-if="submitError"
      :title="submitError"
      type="error"
      :closable="false"
      show-icon
      class="change-password__alert"
    />

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.prevent="handleSubmit"
      @keyup.enter="handleSubmit"
    >
      <el-form-item label="原密码" prop="oldPassword">
        <el-input
          v-model="form.oldPassword"
          type="password"
          show-password
          autocomplete="current-password"
          maxlength="64"
          placeholder="请输入原密码"
          :disabled="submitting"
        />
      </el-form-item>

      <el-form-item label="新密码" prop="newPassword">
        <el-input
          v-model="form.newPassword"
          type="password"
          show-password
          autocomplete="new-password"
          maxlength="64"
          placeholder="请输入新密码"
          :disabled="submitting"
        />
      </el-form-item>

      <el-form-item label="确认新密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          show-password
          autocomplete="new-password"
          maxlength="64"
          placeholder="请再次输入新密码"
          :disabled="submitting"
        />
      </el-form-item>

      <div class="change-password__tip">
        新密码需为 8–64 位 ASCII 可见字符，且同时包含字母和数字。
      </div>
    </el-form>

    <template #footer>
      <el-button :disabled="submitting" @click="handleCancel">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">
        确定修改
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.change-password__alert {
  margin-bottom: 12px;
}

.change-password__tip {
  margin-top: -4px;
  font-size: 12px;
  line-height: 1.6;
  color: #909399;
}
</style>
