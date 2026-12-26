<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import { usePagedList } from '@/composables/usePagedList'
import {
  fetchAnnouncements,
  withdrawAnnouncement,
} from '@/api/content'
import {
  ANNOUNCEMENT_STATUS_LABEL,
  ANNOUNCEMENT_STATUS_TAG_TYPE,
  PUBLISH_TYPE_LABEL,
  SCOPE_TYPE_LABEL,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()

const statusOptions = toSelectOptions(ANNOUNCEMENT_STATUS_LABEL)
const filters = reactive({ status: '', keyword: '' })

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
} = usePagedList(fetchAnnouncements, {
  getParams: () => ({
    status: filters.status || undefined,
    keyword: filters.keyword.trim() || undefined,
  }),
})

const withdrawingId = ref('')

function handleSearch() {
  search()
}

function handleReset() {
  filters.status = ''
  filters.keyword = ''
  search()
}

function goCreate() {
  router.push('/content/announcements/new')
}

function goDetail(row) {
  router.push(`/content/announcements/${encodeURIComponent(row.id)}`)
}

function canWithdraw(row) {
  if (row.status !== 'PUBLISHED' && row.status !== 'SCHEDULED') return false
  if (!row.expireTime) return true
  return new Date(row.expireTime.replace(' ', 'T')).getTime() > Date.now()
}

async function handleWithdraw(row) {
  const expireHint = row.expireTime
    ? `\n过期时间：${row.expireTime}`
    : '\n该公告未设置过期时间。'
  try {
    await ElMessageBox.confirm(
      `撤回后商家端不再展示该公告，且不可恢复。${expireHint}\n确定撤回「${row.title}」吗？`,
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
  withdrawingId.value = String(row.id)
  try {
    await withdrawAnnouncement(row.id)
    ElMessage.success('公告已撤回')
    load()
  } catch (err) {
    ElMessage.error(err?.message || '撤回失败，请刷新后重试')
    load()
  } finally {
    withdrawingId.value = ''
  }
}

function scopeText(row) {
  const label = SCOPE_TYPE_LABEL[row.scopeType] || row.scopeType
  const values = Array.isArray(row.scopeValue) ? row.scopeValue : []
  if (row.scopeType === 'ALL') return label
  if (values.length === 0) return `${label}（未指定）`
  const preview = values.slice(0, 2).join('、')
  return `${label}（${preview}${values.length > 2 ? ` 等 ${values.length} 项` : ''}）`
}

function receiptText(row) {
  if (!row.needReceipt) return '无需回执'
  return `已读 ${displayText(row.readCount, '0')} / 未读 ${displayText(row.unreadCount, '0')}`
}
</script>

<template>
  <div class="admin-page">
    <PageHeader title="公告管理" subtitle="查看公告、发布新公告与撤回未过期公告；无需回执的公告不统计已读/未读">
      <el-button type="primary" :icon="Plus" @click="goCreate">发布公告</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="状态">
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 160px" @change="handleSearch">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题">
          <el-input
            v-model="filters.keyword"
            placeholder="标题关键词"
            clearable
            style="width: 220px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 条公告</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无公告">
        <el-button type="primary" :icon="Plus" @click="goCreate">发布公告</el-button>
      </EmptyState>
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column label="标题" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="goDetail(row)">
              {{ displayText(row.title) }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column label="接收范围" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ scopeText(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="ANNOUNCEMENT_STATUS_LABEL"
              :type-map="ANNOUNCEMENT_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="发布方式" width="100" align="center">
          <template #default="{ row }">
            {{ PUBLISH_TYPE_LABEL[row.publishType] || displayText(row.publishType) }}
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.publishTime) }}</template>
        </el-table-column>
        <el-table-column label="过期时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.expireTime) }}</template>
        </el-table-column>
        <el-table-column label="接收/回执" width="190">
          <template #default="{ row }">
            <div>接收：{{ displayText(row.receiverCount, '0') }}</div>
            <div class="admin-text-muted" style="font-size: 12px">{{ receiptText(row) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="publisherName" label="发布人" width="110" show-overflow-tooltip />
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goDetail(row)">查看详情</el-button>
            <el-button
              v-if="canWithdraw(row)"
              type="danger"
              link
              :loading="withdrawingId === String(row.id)"
              @click="handleWithdraw(row)"
            >
              撤回
            </el-button>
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
