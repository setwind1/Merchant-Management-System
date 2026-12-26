<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <div class="error-page">
    <div class="error-page__code">404</div>
    <h2 class="error-page__title">页面不存在</h2>
    <p class="error-page__desc">
      访问的页面不存在或已被移除，请检查地址是否正确。
    </p>
    <div class="error-page__actions">
      <el-button type="primary" @click="router.replace('/dashboard')">
        返回首页
      </el-button>
      <el-button @click="router.back()">返回上一页</el-button>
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
  color: var(--admin-color-primary);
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
