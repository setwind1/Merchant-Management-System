<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import { usePagedList } from '@/composables/usePagedList'
import { fetchComplaintStats, fetchComplaints } from '@/api/complaint'
import {
  COMPLAINT_STATUS_LABEL,
  COMPLAINT_STATUS_TAG_TYPE,
  COMPLAINT_TYPE_LABEL,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime, toNumber } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const statusOptions = toSelectOptions(COMPLAINT_STATUS_LABEL)
const typeOptions = toSelectOptions(COMPLAINT_TYPE_LABEL)
const sortOptions = [
  { value: '', label: '默认（按提交时间倒序）' },
  { value: 'urgent', label: '紧急优先（超时、6 小时内到期）' },
]

const filters = reactive({
  status: '',
  type: '',
  merchantId: String(route.query.merchantId || ''),
  dateRange: [],
  sort: '',
})

const stats = ref(null)
const statsLoading = ref(false)
const statsError = ref(false)

const {
  page,
  size,
  total,
  list,
  loading,
  error,
  loaded,
  load,
  search,
  setPage,
  setSize,
} = usePagedList(fetchComplaints, {
  getParams: () => ({
    status: filters.status || undefined,
    type: filters.type || undefined,
    merchantId: String(filters.merchantId || '').trim() || undefined,
    start: filters.dateRange?.[0] || undefined,
    end: filters.dateRange?.[1] || undefined,
    sort: filters.sort || undefined,
  }),
})

const statCards = computed(() => {
  const data = stats.value || {}
  return [
    { key: 'total', label: '全部投诉', value: toNumber(data.total), color: '#409eff', status: '' },
    { key: 'waitAccept', label: '待受理', value: toNumber(data.waitAccept), color: '#e6a23c', status: 'WAIT_ACCEPT' },
    { key: 'processing', label: '处理中', value: toNumber(data.processing), color: '#409eff', status: 'PROCESSING' },
    { key: 'waitConfirm', label: '待用户确认', value: toNumber(data.waitConfirm), color: '#e6a23c', status: 'WAIT_CONFIRM' },
    { key: 'closed', label: '已关闭', value: toNumber(data.closed), color: '#67c23a', status: 'CLOSED' },
    { key: 'acceptOverdue', label: '受理超时', value: toNumber(data.acceptOverdue), color: '#f56c6c', status: null },
    { key: 'handleOverdue', label: '处理超时', value: toNumber(data.handleOverdue), color: '#f56c6c', status: null },
    { key: 'dueSoon', label: '6 小时内到期', value: toNumber(data.dueSoon), color: '#e6a23c', status: null },
  ]
})

function buildStatsParams() {
  return {
    type: filters.type || undefined,
    merchantId: String(filters.merchantId || '').trim() || undefined,
    start: filters.dateRange?.[0] || undefined,
    end: filters.dateRange?.[1] || undefined,
  }
}

async function loadStats() {
  statsLoading.value = true
  statsError.value = false
  try {
    stats.value = await fetchComplaintStats(buildStatsParams(), { silentError: true })
  } catch {
    stats.value = null
    statsError.value = true
  } finally {
    statsLoading.value = false
  }
}

function handleSearch() {
  search()
  loadStats()
}

function handleReset() {
  filters.status = ''
  filters.type = ''
  filters.merchantId = ''
  filters.dateRange = []
  filters.sort = ''
  handleSearch()
}

function goDetail(row) {
  router.push(`/complaints/${encodeURIComponent(row.id)}`)
}

function handleStatClick(item) {
  // 仅状态类计数卡片支持一键筛选；超时/即将到期没有对应列表筛选条件
  if (!item || item.status === null) return
  filters.status = item.status
  handleSearch()
}

onMounted(loadStats)

watch(
  () => route.query.merchantId,
  (value) => {
    const next = typeof value === 'string' ? value : ''
    if (next && next !== filters.merchantId) {
      filters.merchantId = next
      handleSearch()
    }
  },
)
</script>

<template>
  <div class="admin-page">
    <PageHeader title="投诉处理" subtitle="查询投诉列表与处理时限；详情页只读查看处理流水与关联订单" />

    <div class="admin-card stats-card">
      <div class="admin-table-toolbar" style="margin-bottom: 12px">
        <span v-if="statsError">投诉计数获取失败，可点击刷新重试</span>
        <span v-else>受理超时与处理超时分开统计；“6 小时内到期”窗口为 6 小时</span>
        <el-button :icon="Refresh" :loading="statsLoading" size="small" @click="loadStats">
          刷新计数
        </el-button>
      </div>
      <div class="stats-grid">
        <div
          v-for="item in statCards"
          :key="item.key"
          class="stats-item"
          :class="{ 'is-clickable': item.status !== null }"
          :title="item.status !== null ? '点击按该状态筛选' : ''"
          @click="handleStatClick(item)"
        >
          <div class="stats-item__label">{{ item.label }}</div>
          <div class="stats-item__value" :style="{ color: item.color }">
            {{ Number.isFinite(item.value) ? item.value : '—' }}
          </div>
        </div>
      </div>
    </div>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="状态">
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 150px" @change="handleSearch">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="filters.type" placeholder="全部类型" clearable style="width: 140px" @change="handleSearch">
            <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="商家 ID">
          <el-input
            v-model="filters.merchantId"
            placeholder="商家 ID（字符串）"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="提交时间">
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 260px"
            @change="handleSearch"
          />
        </el-form-item>
        <el-form-item label="排序">
          <el-select v-model="filters.sort" style="width: 230px" @change="handleSearch">
            <el-option v-for="item in sortOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 条投诉</span>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无投诉数据" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column prop="complaintNo" label="投诉编号" width="160" show-overflow-tooltip />
        <el-table-column label="商家" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.shopName || `商家 #${displayText(row.merchantId)}` }}</template>
        </el-table-column>
        <el-table-column label="用户" width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.userNickname || `用户 #${displayText(row.accountId)}` }}</template>
        </el-table-column>
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">{{ COMPLAINT_TYPE_LABEL[row.type] || displayText(row.type) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="COMPLAINT_STATUS_LABEL"
              :type-map="COMPLAINT_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="摘要" min-width="200" show-overflow-tooltip />
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="受理时限" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.acceptDeadline) }}
            <el-tag v-if="row.acceptOverdue" type="danger" size="small" effect="dark" style="margin-left: 4px">
              已超时
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="处理时限" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.handleDeadline) }}
            <el-tag v-if="row.handleOverdue" type="danger" size="small" effect="dark" style="margin-left: 4px">
              已超时
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goDetail(row)">查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <AppPagination
        v-if="total > 0"
        :page="page"
        :size="size"
        :total="total"
        @update:page="setPage"
        @update:size="setSize"
      />
    </div>
  </div>
</template>

<style scoped>
.stats-card {
  margin-bottom: 16px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 12px;
}

.stats-item {
  padding: 12px;
  border-radius: 6px;
  background: #f5f7fa;
}

.stats-item.is-clickable {
  cursor: pointer;
}

.stats-item__label {
  font-size: 12px;
  color: #909399;
  margin-bottom: 6px;
}

.stats-item__value {
  font-size: 22px;
  font-weight: 600;
  line-height: 1.2;
}
</style>
