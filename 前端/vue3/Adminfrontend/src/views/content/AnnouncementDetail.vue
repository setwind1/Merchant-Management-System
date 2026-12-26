<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import {
  fetchAnnouncementDetail,
  fetchAnnouncementReceivers,
  withdrawAnnouncement,
} from '@/api/content'
import { useDictStore } from '@/stores/dict'
import {
  ANNOUNCEMENT_STATUS_LABEL,
  ANNOUNCEMENT_STATUS_TAG_TYPE,
  PUBLISH_TYPE_LABEL,
  SCOPE_TYPE_LABEL,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'


const route = useRoute()
const router = useRouter()
const dict = useDictStore()

const loading = ref(false)
const error = ref('')
const detail = ref(null)
const withdrawing = ref(false)

const receiverDrawer = ref(false)
const receiverRead = ref('')
const receiverPage = ref(1)
const receiverSize = ref(10)
const receiverTotal = ref(0)
const receiverList = ref([])
const receiverLoading = ref(false)
const receiverError = ref('')
const receiverLoaded = ref(false)

const announcementId = computed(() => String(route.params.id || ''))

async function load() {
  if (!announcementId.value) return
  loading.value = true
  error.value = ''
  try {
    detail.value = await fetchAnnouncementDetail(announcementId.value, { silentError: true })
  } catch (err) {
    detail.value = null
    error.value = err?.message || '公告详情加载失败'
  } finally {
    loading.value = false
  }
}

watch(announcementId, (id) => {
  if (id) load()
}, { immediate: true })

onMounted(() => {
  dict.ensure('MERCHANT_CATEGORY').catch(() => {})
})

const canWithdraw = computed(() => {
  const row = detail.value
  if (!row) return false
  if (row.status !== 'PUBLISHED' && row.status !== 'SCHEDULED') return false
  if (!row.expireTime) return true
  return new Date(row.expireTime.replace(' ', 'T')).getTime() > Date.now()
})

const scopeText = computed(() => {
  const row = detail.value
  if (!row) return ''
  const label = SCOPE_TYPE_LABEL[row.scopeType] || row.scopeType
  const values = Array.isArray(row.scopeValue) ? row.scopeValue : []
  if (row.scopeType === 'ALL') return label
  if (values.length === 0) return `${label}（未指定）`
  if (row.scopeType === 'CATEGORY') {
    return `${label}：${values.map((code) => dict.labelOf('MERCHANT_CATEGORY', code)).join('、')}`
  }
  return `${label}：${values.join('、')}`
})

function goBack() {
  router.push('/content/announcements')
}

async function handleWithdraw() {
  const row = detail.value
  if (!row) return
  try {
    await ElMessageBox.confirm(
      `撤回后商家端不再展示该公告，且不可恢复。\n确定撤回「${row.title}」吗？`,
      '撤回公告',
      {
        type: 'warning',
        confirmButtonText: '确认撤回',
        cancelButtonText: '取消',
      },
    )
  } catch {
    return
  }
  withdrawing.value = true
  try {
    await withdrawAnnouncement(row.id)
    ElMessage.success('公告已撤回')
    await load()
  } catch (err) {
    ElMessage.error(err?.message || '撤回失败，请刷新后重试')
    await load()
  } finally {
    withdrawing.value = false
  }
}

function goCreateTask() {
  router.push('/content/tasks/new')
}

function openReceivers() {
  if (!detail.value?.needReceipt) return
  receiverRead.value = ''
  receiverPage.value = 1
  receiverDrawer.value = true
  loadReceivers()
}

async function loadReceivers() {
  if (!detail.value?.needReceipt) return
  receiverLoading.value = true
  receiverError.value = ''
  try {
    const params = { page: receiverPage.value, size: receiverSize.value }
    if (receiverRead.value === 'READ') params.read = true
    else if (receiverRead.value === 'UNREAD') params.read = false
    const data = await fetchAnnouncementReceivers(detail.value.id, params, { silentError: true })
    receiverList.value = Array.isArray(data?.list) ? data.list : []
    const total = Number(data?.total)
    receiverTotal.value = Number.isFinite(total) ? total : 0
    receiverLoaded.value = true
  } catch (err) {
    receiverList.value = []
    receiverTotal.value = 0
    receiverLoaded.value = true
    receiverError.value = err?.message || '已读名单加载失败'
  } finally {
    receiverLoading.value = false
  }
}

watch([receiverPage, receiverSize], () => {
  if (receiverDrawer.value) loadReceivers()
})

function handleReceiverReadChange() {
  receiverPage.value = 1
  loadReceivers()
}

function setReceiverPage(value) {
  receiverPage.value = value
}

function setReceiverSize(value) {
  receiverSize.value = value
  receiverPage.value = 1
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="detail ? `公告详情 · ${detail.title}` : '公告详情'">
      <template #subtitle>
        <span v-if="detail">
          公告 ID：<span class="admin-mono">{{ displayText(detail.id) }}</span>
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回公告列表</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <div v-if="detail" class="admin-card">
        <div class="announcement-head">
          <div class="announcement-head__left">
            <StatusTag
              :value="detail.status"
              :map="ANNOUNCEMENT_STATUS_LABEL"
              :type-map="ANNOUNCEMENT_STATUS_TAG_TYPE"
            />
            <el-tag type="info" effect="plain">
              {{ PUBLISH_TYPE_LABEL[detail.publishType] || displayText(detail.publishType) }}
            </el-tag>
            <span class="admin-text-muted">
              {{ detail.needReceipt ? '需要已读回执' : '无需回执' }}
            </span>
          </div>
          <div class="announcement-head__actions">
            <el-button
              v-if="detail.needReceipt"
              type="primary"
              plain
              @click="openReceivers"
            >
              查看已读/未读名单
            </el-button>
            <el-button
              v-if="canWithdraw"
              type="danger"
              :loading="withdrawing"
              @click="handleWithdraw"
            >
              撤回公告
            </el-button>
          </div>
        </div>

        <el-alert
          v-if="(detail.status === 'PUBLISHED' || detail.status === 'SCHEDULED') && detail.expireTime && !canWithdraw"
          type="info"
          :closable="false"
          show-icon
          title="该公告已过期，后端不允许撤回"
          style="margin-bottom: 12px"
        />

        <el-descriptions :column="3" border>
          <el-descriptions-item label="公告标题" :span="3">{{ displayText(detail.title) }}</el-descriptions-item>
          <el-descriptions-item label="发布人">{{ displayText(detail.publisherName) }}</el-descriptions-item>
          <el-descriptions-item label="发布时间">{{ formatDateTime(detail.publishTime) }}</el-descriptions-item>
          <el-descriptions-item label="过期时间">{{ formatDateTime(detail.expireTime) }}</el-descriptions-item>
          <el-descriptions-item label="接收范围" :span="2">{{ scopeText }}</el-descriptions-item>
          <el-descriptions-item label="接收商家数">{{ displayText(detail.receiverCount, '0') }}</el-descriptions-item>
          <el-descriptions-item label="已读">
            {{ detail.needReceipt ? displayText(detail.readCount, '0') : '无需回执' }}
          </el-descriptions-item>
          <el-descriptions-item label="未读">
            {{ detail.needReceipt ? displayText(detail.unreadCount, '0') : '无需回执' }}
          </el-descriptions-item>
          <el-descriptions-item label="撤回时间">{{ formatDateTime(detail.withdrawTime) }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="公告 ID">
            <span class="admin-mono">{{ displayText(detail.id) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="公告正文" :span="3">
            <div class="announcement-content">{{ displayText(detail.content) }}</div>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div v-if="detail" class="admin-card">
        <div class="admin-section-title">后续操作</div>
        <p class="admin-text-muted" style="margin: 0 0 12px">
          公告为单向通知；如需商家提交材料或反馈，请改发任务。
        </p>
        <el-button @click="goCreateTask">去下发任务</el-button>
      </div>
    </div>

    <el-drawer
      v-model="receiverDrawer"
      :title="detail ? `公告接收名单 · ${detail.title}` : '公告接收名单'"
      size="55%"
      destroy-on-close
    >
      <div class="receiver-toolbar">
        <el-radio-group v-model="receiverRead" @change="handleReceiverReadChange">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="READ">已读</el-radio-button>
          <el-radio-button value="UNREAD">未读</el-radio-button>
        </el-radio-group>
        <el-button :loading="receiverLoading" @click="loadReceivers">刷新</el-button>
      </div>

      <ErrorState v-if="receiverError" :message="receiverError" @retry="loadReceivers" />
      <EmptyState
        v-else-if="receiverLoaded && !receiverLoading && receiverList.length === 0"
        description="当前条件下没有接收记录"
      />
      <el-table v-else v-loading="receiverLoading" :data="receiverList" border size="small" row-key="merchantId">
        <el-table-column label="商家" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.shopName || `商家 #${displayText(row.merchantId)}` }}</template>
        </el-table-column>
        <el-table-column label="商家 ID" width="190">
          <template #default="{ row }"><span class="admin-mono">{{ row.merchantId }}</span></template>
        </el-table-column>
        <el-table-column label="是否已读" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.read ? 'success' : 'info'" size="small">
              {{ row.read ? '已读' : '未读' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="阅读时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.readTime) }}</template>
        </el-table-column>
      </el-table>

      <AppPagination
        v-if="receiverTotal > 0"
        :page="receiverPage"
        :size="receiverSize"
        :total="receiverTotal"
        @update:page="setReceiverPage"
        @update:size="setReceiverSize"
      />
    </el-drawer>
  </div>
</template>

<style scoped>
.announcement-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.announcement-head__left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.announcement-head__actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.announcement-content {
  white-space: pre-wrap;
  line-height: 1.8;
  word-break: break-word;
}

.receiver-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
</style>
