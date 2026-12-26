<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'

const router = useRouter()
const auth = useAuthStore()
const dict = useDictStore()

function goHome() {
  router.replace('/dashboard')
}

async function handleLogout() {
  await auth.logout()
  dict.clear()
  router.replace({ path: '/login' })
}
</script>

<template>
  <div class="error-page">
    <div class="error-page__code">403</div>
    <h2 class="error-page__title">无权限访问</h2>
    <p class="error-page__desc">
      当前账号没有该页面所属模块的访问权限，请联系超级管理员分配对应模块后重新登录。
    </p>
    <div class="error-page__actions">
      <el-button type="primary" @click="goHome">返回首页</el-button>
      <el-button v-if="auth.isLoggedIn" @click="handleLogout">退出登录</el-button>
      <el-button v-else @click="router.replace('/login')">去登录</el-button>
    </div>
  </div>
</template>

<style scoped>
.error-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24px;
  text-align: center;
  background: #f5f7fa;
}

.error-page__code {
  font-size: 88px;
  font-weight: 700;
  line-height: 1;
  color: var(--admin-color-warning);
  letter-spacing: 4px;
}

.error-page__title {
  margin: 16px 0 8px;
  font-size: 22px;
  color: #303133;
}

.error-page__desc {
  margin: 0 0 24px;
  max-width: 420px;
  font-size: 14px;
  line-height: 1.7;
  color: #909399;
}

.error-page__actions {
  display: flex;
  gap: 12px;
}
</style>
