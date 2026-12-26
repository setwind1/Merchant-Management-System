<script setup>
import { computed, markRaw, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  DocumentChecked,
  ChatDotSquare,
  Calendar,
  Bell,
  Refresh,
  Shop,
  Tickets,
  User,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { fetchPendingApplications } from '@/api/merchant'
import { fetchComplaints } from '@/api/complaint'
import { fetchInspectionPlans, fetchRectifications } from '@/api/inspection'
import { displayText } from '@/utils/format'

const router = useRouter()
const auth = useAuthStore()

const moduleEntries = [
  {
    module: 'MERCHANT_AUDIT',
    title: '商家审核',
    description: '查看待审核商家申请与逐项审核',
    path: '/merchant-audit',
    icon: markRaw(DocumentChecked),
    color: '#409eff',
  },
  {
    module: 'MERCHANT_PROFILE',
    title: '商家档案',
    description: '维护商家档案、停用恢复与位置修正',
    path: '/merchants',
    icon: markRaw(Shop),
    color: '#67c23a',
  },
  {
    module: 'ANNOUNCEMENT_TASK',
    title: '公告与任务',
    description: '发布公告、下发任务并跟踪接收情况',
    path: '/content/announcements',
    icon: markRaw(Bell),
    color: '#e6a23c',
  },
  {
    module: 'INSPECTION',
    title: '巡检管理',
    description: '巡检模板、计划、记录与整改复核',
    path: '/inspection/plans',
    icon: markRaw(Calendar),
    color: '#7c5cfc',
  },
  {
    module: 'COMPLAINT',
    title: '投诉处理',
    description: '投诉受理、处理与申诉复核',
    path: '/complaints',
    icon: markRaw(ChatDotSquare),
    color: '#f56c6c',
  },
  {
    module: 'USER',
    title: '用户管理',
    description: '用户查询、封禁解封与手机号维护',
    path: '/users',
    icon: markRaw(User),
    color: '#13c2c2',
  },
  {
    module: 'AUDIT_LOG',
    title: '审计日志',
    description: '查询敏感操作与操作快照',
    path: '/audit-logs',
    icon: markRaw(Tickets),
    color: '#909399',
  },
]

const quickEntries = computed(() =>
  moduleEntries.filter((entry) => auth.hasModule(entry.module)),
)

const today = () => {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

const todoLoading = ref(false)
const todoError = ref('')
const todos = reactive([
  {
    key: 'pendingAudit',
    module: 'MERCHANT_AUDIT',
    title: '待审核商家',
    count: null,
    path: '/merchant-audit',
    icon: markRaw(DocumentChecked),
    color: '#409eff',
  },
  {
    key: 'waitAccept',
    module: 'COMPLAINT',
    title: '待受理投诉',
    count: null,
    path: '/complaints',
    icon: markRaw(ChatDotSquare),
    color: '#f56c6c',
  },
  {
    key: 'waitReview',
    module: 'INSPECTION',
    title: '待复核整改',
    count: null,
    path: '/inspection/rectifications',
    icon: markRaw(Calendar),
    color: '#e6a23c',
  },
  {
    key: 'todayPlans',
    module: 'INSPECTION',
    title: '今日待执行巡检',
    count: null,
    path: '/inspection/plans',
    icon: markRaw(Shop),
    color: '#7c5cfc',
  },
])

const visibleTodos = computed(() =>
  todos.filter((item) => auth.hasModule(item.module)),
)

function totalOf(data) {
  const total = Number(data?.total ?? 0)
  return Number.isFinite(total) ? total : 0
}

async function loadTodos() {
  if (visibleTodos.value.length === 0) return
  todoLoading.value = true
  todoError.value = ''

  const tasks = []
  if (auth.hasModule('MERCHANT_AUDIT')) {
    tasks.push(
      fetchPendingApplications(
        { page: 1, size: 1 },
        { silentError: true },
      ).then((data) => {
        todos.find((item) => item.key === 'pendingAudit').count = totalOf(data)
      }),
    )
  }
  if (auth.hasModule('COMPLAINT')) {
    tasks.push(
      fetchComplaints(
        { status: 'WAIT_ACCEPT', page: 1, size: 1 },
        { silentError: true },
      ).then((data) => {
        todos.find((item) => item.key === 'waitAccept').count = totalOf(data)
      }),
    )
  }
  if (auth.hasModule('INSPECTION')) {
    tasks.push(
      fetchRectifications(
        { status: 'WAIT_REVIEW', page: 1, size: 1 },
        { silentError: true },
      ).then((data) => {
        todos.find((item) => item.key === 'waitReview').count = totalOf(data)
      }),
    )
    tasks.push(
      fetchInspectionPlans({ date: today() }, { silentError: true }).then((list) => {
        const plans = Array.isArray(list) ? list : []
        todos.find((item) => item.key === 'todayPlans').count = plans.filter(
          (plan) => plan.status === 'WAIT_EXEC',
        ).length
      }),
    )
  }

  const results = await Promise.allSettled(tasks)
  if (results.some((item) => item.status === 'rejected')) {
    todoError.value = '部分待办数量获取失败，可点击刷新重试'
  } else {
    todoError.value = ''
  }
  todoLoading.value = false
}

onMounted(loadTodos)

function go(path) {
  if (path) router.push(path)
}

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})
</script>

<template>
  <div class="admin-page dashboard">
    <div class="dashboard__welcome admin-card">
      <div class="dashboard__welcome-main">
        <h2>{{ greeting }}，{{ auth.displayName }}</h2>
        <p>
          <span v-if="auth.username">账号：{{ auth.username }}</span>
          <span v-if="auth.adminId"> · 管理员 ID：{{ displayText(auth.adminId) }}</span>
          <span v-if="auth.superAdmin"> · 超级管理员</span>
          <span v-else> · 已分配 {{ auth.modules.length }} 个模块</span>
        </p>
      </div>
      <el-button :icon="Refresh" :loading="todoLoading" @click="loadTodos">
        刷新待办
      </el-button>
    </div>

    <el-alert
      v-if="todoError"
      :title="todoError"
      type="warning"
      show-icon
      :closable="false"
      class="dashboard__alert"
    />

    <template v-if="visibleTodos.length">
      <div class="dashboard__section-title">待办概览</div>
      <div class="dashboard__todos">
        <div
          v-for="item in visibleTodos"
          :key="item.key"
          class="dashboard__todo admin-card"
          role="button"
          tabindex="0"
          @click="go(item.path)"
          @keyup.enter="go(item.path)"
        >
          <div class="dashboard__todo-icon" :style="{ color: item.color }">
            <el-icon :size="22"><component :is="item.icon" /></el-icon>
          </div>
          <div class="dashboard__todo-body">
            <div class="dashboard__todo-title">{{ item.title }}</div>
            <div class="dashboard__todo-count">
              <template v-if="item.count === null">
                <span class="admin-text-muted">—</span>
              </template>
              <template v-else>{{ item.count }}</template>
            </div>
          </div>
        </div>
      </div>
    </template>

    <div class="dashboard__section-title">快捷入口</div>
    <div v-if="quickEntries.length" class="dashboard__modules">
      <div
        v-for="entry in quickEntries"
        :key="entry.module"
        class="dashboard__module admin-card"
        role="button"
        tabindex="0"
        @click="go(entry.path)"
        @keyup.enter="go(entry.path)"
      >
        <div class="dashboard__module-icon" :style="{ background: `${entry.color}1a`, color: entry.color }">
          <el-icon :size="22"><component :is="entry.icon" /></el-icon>
        </div>
        <div class="dashboard__module-body">
          <div class="dashboard__module-title">{{ entry.title }}</div>
          <div class="dashboard__module-desc">{{ entry.description }}</div>
        </div>
      </div>
    </div>
    <el-empty
      v-else
      description="当前账号未分配业务模块，请联系超级管理员"
    />

    <div v-if="auth.superAdmin" class="dashboard__section-title">系统管理</div>
    <div v-if="auth.superAdmin" class="dashboard__modules">
      <div
        class="dashboard__module admin-card"
        role="button"
        tabindex="0"
        @click="go('/admins')"
        @keyup.enter="go('/admins')"
      >
        <div class="dashboard__module-icon" style="background: #e6a23c1a; color: #e6a23c">
          <el-icon :size="22"><User /></el-icon>
        </div>
        <div class="dashboard__module-body">
          <div class="dashboard__module-title">管理员账号</div>
          <div class="dashboard__module-desc">新增、停用与重置管理员（仅超级管理员）</div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.dashboard__welcome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.dashboard__welcome-main h2 {
  margin: 0 0 8px;
  font-size: 20px;
  color: #303133;
}

.dashboard__welcome-main p {
  margin: 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.6;
}

.dashboard__alert {
  margin: 0;
}

.dashboard__section-title {
  margin-top: 8px;
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.dashboard__todos {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
}

.dashboard__todo {
  display: flex;
  align-items: center;
  gap: 14px;
  cursor: pointer;
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}

.dashboard__todo:hover {
  box-shadow: 0 4px 16px rgba(31, 45, 61, 0.12);
  transform: translateY(-1px);
}

.dashboard__todo-icon {
  width: 44px;
  height: 44px;
  border-radius: 8px;
  background: #f5f7fa;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.dashboard__todo-body {
  min-width: 0;
}

.dashboard__todo-title {
  font-size: 13px;
  color: #909399;
}

.dashboard__todo-count {
  margin-top: 4px;
  font-size: 24px;
  font-weight: 600;
  color: #303133;
  line-height: 1.2;
}

.dashboard__modules {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
}

.dashboard__module {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  cursor: pointer;
  transition: box-shadow 0.2s ease, transform 0.2s ease;
}

.dashboard__module:hover {
  box-shadow: 0 4px 16px rgba(31, 45, 61, 0.12);
  transform: translateY(-1px);
}

.dashboard__module-icon {
  width: 44px;
  height: 44px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.dashboard__module-body {
  min-width: 0;
}

.dashboard__module-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}

.dashboard__module-desc {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}
</style>
