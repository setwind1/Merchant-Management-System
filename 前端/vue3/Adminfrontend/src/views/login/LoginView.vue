<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Key, Lock, Refresh, User } from '@element-plus/icons-vue'
import { fetchCaptcha } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'
import { ERROR_CODES } from '@/constants/enums'
import { resolveRedirect } from '@/utils/redirect'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const dict = useDictStore()

const formRef = ref(null)
const form = reactive({
  username: '',
  password: '',
  captchaCode: '',
})

const captchaImage = ref('')
const captchaId = ref('')
const captchaLoading = ref(false)
const captchaFailed = ref(false)
const submitting = ref(false)
const errorMessage = ref('')

const rules = {
  username: [
    { required: true, message: '请输入管理员账号', trigger: 'blur' },
    { max: 50, message: '账号不能超过 50 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { max: 64, message: '密码不能超过 64 个字符', trigger: 'blur' },
  ],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
}

const redirectTarget = computed(() =>
  resolveRedirect(route.query.redirect, '/dashboard'),
)

async function loadCaptcha() {
  if (captchaLoading.value) return
  captchaLoading.value = true
  captchaFailed.value = false
  try {
    const data = await fetchCaptcha()
    captchaId.value = data?.captchaId || ''
    captchaImage.value = data?.image || ''
    form.captchaCode = ''
    if (!captchaId.value || !captchaImage.value) {
      captchaFailed.value = true
    }
  } catch (error) {
    captchaId.value = ''
    captchaImage.value = ''
    captchaFailed.value = true
    errorMessage.value = error?.message || '验证码获取失败，请稍后重试'
  } finally {
    captchaLoading.value = false
  }
}

onMounted(loadCaptcha)

function handleCaptchaClick() {
  if (captchaLoading.value) return
  loadCaptcha()
}

async function handleSubmit() {
  if (submitting.value) return

  const valid = await formRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  if (!captchaId.value) {
    errorMessage.value = '验证码已失效，请重新获取验证码'
    await loadCaptcha()
    return
  }

  submitting.value = true
  errorMessage.value = ''
  try {
    await auth.login({
      username: form.username.trim(),
      password: form.password,
      captchaId: captchaId.value,
      captchaCode: form.captchaCode.trim(),
    })
    dict.clear()
    ElMessage.success('登录成功')
    router.replace(redirectTarget.value)
  } catch (error) {
    handleLoginError(error)
  } finally {
    submitting.value = false
  }
}

async function handleLoginError(error) {
  const code = error?.code
  errorMessage.value = error?.message || '登录失败，请稍后重试'

  if (code === ERROR_CODES.ADMIN_LOGIN_FAILED) {
    form.password = ''
    form.captchaCode = ''
    await loadCaptcha()
  } else if (code === ERROR_CODES.ADMIN_LOCKED || code === ERROR_CODES.ADMIN_DISABLED) {
    form.password = ''
    form.captchaCode = ''
    await loadCaptcha()
  } else if (code === ERROR_CODES.CAPTCHA_INVALID) {
    form.captchaCode = ''
    await loadCaptcha()
  } else if (code === ERROR_CODES.PARAM_INVALID) {
    await loadCaptcha()
  } else if (error?.status === 0) {
    // 网络错误或超时时保留输入，仅提示；验证码可能仍有效
  } else {
    await loadCaptcha()
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-page__brand">
      <div class="login-page__brand-content">
        <div class="login-page__brand-logo">商</div>
        <h1 class="login-page__brand-title">商户管理系统</h1>
        <p class="login-page__brand-subtitle">管理端 · 商户审核、巡检、投诉与用户管理</p>
        <ul class="login-page__brand-points">
          <li>商家入驻与档案全流程管理</li>
          <li>公告任务下发与接收跟踪</li>
          <li>巡检整改闭环与投诉处理</li>
        </ul>
      </div>
    </div>

    <div class="login-page__panel">
      <div class="login-page__card">
        <div class="login-page__card-head">
          <h2>管理员登录</h2>
          <p>请使用管理员账号和图形验证码登录</p>
        </div>

        <el-alert
          v-if="errorMessage"
          :title="errorMessage"
          type="error"
          :closable="false"
          show-icon
          class="login-page__alert"
        />

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @submit.prevent="handleSubmit"
        >
          <el-form-item label="管理员账号" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入账号"
              autocomplete="username"
              maxlength="50"
              :prefix-icon="User"
              :disabled="submitting"
              @keyup.enter="handleSubmit"
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              autocomplete="current-password"
              maxlength="64"
              show-password
              :prefix-icon="Lock"
              :disabled="submitting"
              @keyup.enter="handleSubmit"
            />
          </el-form-item>

          <el-form-item label="图形验证码" prop="captchaCode">
            <div class="login-page__captcha-row">
              <el-input
                v-model="form.captchaCode"
                placeholder="请输入验证码"
                autocomplete="off"
                maxlength="6"
                :prefix-icon="Key"
                :disabled="submitting"
                @keyup.enter="handleSubmit"
              />
              <button
                type="button"
                class="login-page__captcha"
                :disabled="captchaLoading"
                title="点击换一张"
                @click="handleCaptchaClick"
              >
                <img
                  v-if="captchaImage"
                  :src="captchaImage"
                  alt="图形验证码"
                  class="login-page__captcha-img"
                  :class="{ 'is-loading': captchaLoading }"
                />
                <span v-else class="login-page__captcha-placeholder">
                  <el-icon :class="{ 'is-loading': captchaLoading }">
                    <Refresh />
                  </el-icon>
                  {{ captchaLoading ? '加载中' : captchaFailed ? '加载失败，点击重试' : '点击获取' }}
                </span>
              </button>
            </div>
            <div class="login-page__captcha-tip">
              看不清？点击图片更换验证码
            </div>
          </el-form-item>

          <el-button
            type="primary"
            class="login-page__submit"
            size="large"
            :loading="submitting"
            @click="handleSubmit"
          >
            登 录
          </el-button>
        </el-form>

        <p class="login-page__footer-tip">
          连续 5 次密码错误将锁定账号 10 分钟
        </p>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  width: 100%;
  background: #f5f7fa;
}

.login-page__brand {
  flex: 1 1 52%;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
  color: #fff;
  background: linear-gradient(135deg, #0b2545 0%, #134074 45%, #1f6feb 100%);
}

.login-page__brand-content {
  max-width: 420px;
}

.login-page__brand-logo {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.16);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  font-weight: 700;
  margin-bottom: 20px;
}

.login-page__brand-title {
  margin: 0 0 8px;
  font-size: 30px;
  letter-spacing: 2px;
}

.login-page__brand-subtitle {
  margin: 0 0 28px;
  font-size: 15px;
  color: rgba(255, 255, 255, 0.78);
  line-height: 1.7;
}

.login-page__brand-points {
  margin: 0;
  padding-left: 18px;
  color: rgba(255, 255, 255, 0.82);
  line-height: 2;
  font-size: 14px;
}

.login-page__panel {
  flex: 1 1 48%;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
}

.login-page__card {
  width: 100%;
  max-width: 400px;
  background: #fff;
  border-radius: 10px;
  padding: 32px;
  box-shadow: 0 8px 28px rgba(31, 45, 61, 0.08);
}

.login-page__card-head {
  margin-bottom: 20px;
}

.login-page__card-head h2 {
  margin: 0 0 6px;
  font-size: 22px;
  color: #303133;
}

.login-page__card-head p {
  margin: 0;
  font-size: 13px;
  color: #909399;
}

.login-page__alert {
  margin-bottom: 16px;
}

.login-page__captcha-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.login-page__captcha-row :deep(.el-input) {
  flex: 1;
  min-width: 0;
}

.login-page__captcha {
  width: 128px;
  height: 40px;
  flex-shrink: 0;
  padding: 0;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #f5f7fa;
  cursor: pointer;
  overflow: hidden;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.login-page__captcha:disabled {
  cursor: not-allowed;
  opacity: 0.7;
}

.login-page__captcha-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.login-page__captcha-img.is-loading {
  opacity: 0.4;
}

.login-page__captcha-placeholder {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #909399;
}

.login-page__captcha-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
  line-height: 1.4;
}

.login-page__submit {
  width: 100%;
  margin-top: 4px;
  letter-spacing: 2px;
}

.login-page__footer-tip {
  margin: 16px 0 0;
  text-align: center;
  font-size: 12px;
  color: #a8abb2;
}

@media (max-width: 900px) {
  .login-page__brand {
    display: none;
  }
  .login-page__panel {
    flex: 1 1 100%;
  }
}
</style>
