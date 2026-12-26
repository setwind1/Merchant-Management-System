<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  Bell,
  Calendar,
  ChatDotSquare,
  DocumentChecked,
  Expand,
  Fold,
  HomeFilled,
  Key,
  Shop,
  SwitchButton,
  Tickets,
  User,
  UserFilled,
} from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'
import { useAccessibleMenu } from '@/composables/useAccessibleMenu'
import ChangePasswordDialog from '@/components/ChangePasswordDialog.vue'

const iconMap = {
  HomeFilled,
  DocumentChecked,
  Shop,
  Bell,
  Calendar,
  ChatDotSquare,
  User,
  Tickets,
  UserFilled,
}

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const dict = useDictStore()
const menu = useAccessibleMenu()

const collapsed = ref(false)
const passwordDialogVisible = ref(false)

const routeTitle = computed(() => route.meta?.title || '')
const activeMenuPath = computed(() => route.meta?.activeMenu || route.path)

function handleMenuSelect() {
  // 小屏下点击菜单后自动收起能扩大内容区
  if (window.innerWidth < 1200) collapsed.value = true
}

async function handleCommand(command) {
  if (command === 'password') {
    passwordDialogVisible.value = true
  } else if (command === 'logout') {
    await handleLogout()
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定退出当前管理员账号吗？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }

  await auth.logout()
  dict.clear()
  ElMessage.success('已退出登录')
  router.replace({ path: '/login' })
}

function handlePasswordSuccess() {
  // 改密成功后所有旧令牌已失效，主动清理并跳转登录页
  auth.clear()
  dict.clear()
  router.replace({ path: '/login' })
}
</script>

<template>
  <el-container class="admin-layout">
    <el-aside
      class="admin-layout__aside"
      :width="collapsed ? '64px' : '210px'"
    >
      <div class="admin-layout__logo" :class="{ 'is-collapsed': collapsed }">
        <span class="admin-layout__logo-mark">商</span>
        <span v-if="!collapsed" class="admin-layout__logo-text">商户管理系统</span>
      </div>

      <el-scrollbar class="admin-layout__menu-wrap">
        <el-menu
          :default-active="activeMenuPath"
          :collapse="collapsed"
          :collapse-transition="false"
          background-color="#001529"
          text-color="#c0c4cc"
          active-text-color="#ffffff"
          router
          unique-opened
          @select="handleMenuSelect"
        >
          <template v-for="entry in menu" :key="entry.type === 'group' ? entry.key : entry.path">
            <el-sub-menu v-if="entry.type === 'group'" :index="entry.key">
              <template #title>
                <el-icon v-if="entry.icon && iconMap[entry.icon]">
                  <component :is="iconMap[entry.icon]" />
                </el-icon>
                <span>{{ entry.title }}</span>
              </template>
              <el-menu-item
                v-for="item in entry.children"
                :key="item.path"
                :index="item.path"
              >
                {{ item.title }}
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="entry.path">
              <el-icon v-if="entry.icon && iconMap[entry.icon]">
                <component :is="iconMap[entry.icon]" />
              </el-icon>
              <template #title>{{ entry.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container class="admin-layout__body">
      <el-header class="admin-layout__header" height="56px">
        <div class="admin-layout__header-left">
          <el-button
            link
            class="admin-layout__collapse"
            :title="collapsed ? '展开菜单' : '收起菜单'"
            @click="collapsed = !collapsed"
          >
            <el-icon :size="18">
              <component :is="collapsed ? Expand : Fold" />
            </el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="routeTitle && route.path !== '/dashboard'">
              {{ routeTitle }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="admin-layout__header-right">
          <el-dropdown trigger="click" @command="handleCommand">
            <span class="admin-layout__user">
              <el-avatar :size="28" class="admin-layout__avatar">
                {{ (auth.displayName || '管').slice(0, 1) }}
              </el-avatar>
              <span class="admin-layout__name">{{ auth.displayName }}</span>
              <el-tag v-if="auth.superAdmin" size="small" type="warning">
                超级管理员
              </el-tag>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">
                  <el-icon><Key /></el-icon>
                  修改密码
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="admin-layout__main">
        <router-view />
      </el-main>
    </el-container>

    <ChangePasswordDialog
      v-model="passwordDialogVisible"
      @success="handlePasswordSuccess"
    />
  </el-container>
</template>

<style scoped>
.admin-layout {
  height: 100vh;
  width: 100%;
  overflow: hidden;
}

.admin-layout__aside {
  background: var(--admin-sidebar-bg);
  transition: width 0.2s ease;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.admin-layout__logo {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  flex-shrink: 0;
}

.admin-layout__logo-mark {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  background: var(--admin-sidebar-active-bg);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
}

.admin-layout__menu-wrap {
  flex: 1;
  min-height: 0;
}

.admin-layout__menu-wrap :deep(.el-menu) {
  border-right: none;
}

.admin-layout__body {
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.admin-layout__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  padding: 0 16px;
  flex-shrink: 0;
}

.admin-layout__header-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.admin-layout__collapse {
  padding: 4px;
  color: #606266;
}

.admin-layout__header-right {
  display: flex;
  align-items: center;
}

.admin-layout__user {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: #303133;
  outline: none;
}

.admin-layout__avatar {
  background: var(--admin-color-primary);
  color: #fff;
  font-size: 13px;
}

.admin-layout__name {
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.admin-layout__main {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 0;
  background: var(--admin-layout-bg);
}
</style>
