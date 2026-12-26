<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import { usePagedList } from '@/composables/usePagedList'
import { closeTask, fetchTasks, remindTask } from '@/api/content'
import {
  MATERIAL_TYPE_LABEL,
  SCOPE_TYPE_LABEL,
  TASK_STATUS_LABEL,
  TASK_STATUS_TAG_TYPE,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()

const statusOptions = toSelectOptions(TASK_STATUS_LABEL)
const filters = reactive({ status: '' })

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
} = usePagedList(fetchTasks, {
  getParams: () => ({ status: filters.status || undefined }),
})

const operatingId = ref('')
const operatingAction = ref('')

function handleSearch() {
  search()
}

function handleReset() {
  filters.status = ''
  search()
}

function goCreate() {
  router.push('/content/tasks/new')
}

function goDetail(row) {
  router.push(`/content/tasks/${encodeURIComponent(row.id)}`)
}

function goReceivers(row) {
  router.push(`/content/tasks/${encodeURIComponent(row.id)}/receivers`)
}

function scopeText(row) {
  const label = SCOPE_TYPE_LABEL[row.scopeType] || row.scopeType
  if (row.scopeType === 'ALL') return label
  const values = Array.isArray(row.scopeValue) ? row.scopeValue : []
  if (values.length === 0) return `${label}（未指定）`
  return `${label}（${values.length} 项）`
}

function materialText(row) {
  const parts = String(row.materialType || '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
  return parts.map((part) => MATERIAL_TYPE_LABEL[part] || part).join('、') || '—'
}

async function handleRemind(row) {
  try {
    await ElMessageBox.confirm(
      `将向任务「${row.title}」中尚未提交的商家发送催办提醒（当前待提交 ${displayText(row.waitSubmitCount, '0')} 家，其中逾期 ${displayText(row.pendingOverdueCount, '0')} 家）。\n已提交、已通过、已驳回的接收者不会收到催办。确定发送吗？`,
      '一键催办',
      { type: 'info', confirmButtonText: '发送催办', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  operatingId.value = String(row.id)
  operatingAction.value = 'remind'
  try {
    const count = await remindTask(row.id)
    ElMessage.success(`已发送催办 ${displayText(count, '0')} 条`)
    load()
  } catch (err) {
    ElMessage.error(err?.message || '催办失败，请刷新后重试')
    load()
  } finally {
    operatingId.value = ''
    operatingAction.value = ''
  }
}

async function handleClose(row) {
  try {
    await ElMessageBox.confirm(
      `关闭任务「${row.title}」后，商家端不再接收新提交，已提交的记录仍可审核。\n确定关闭该任务吗？`,
      '关闭任务',
      { type: 'warning', confirmButtonText: '确认关闭', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  operatingId.value = String(row.id)
  operatingAction.value = 'close'
  try {
    await closeTask(row.id)
    ElMessage.success('任务已关闭')
    load()
  } catch (err) {
    ElMessage.error(err?.message || '关闭失败，请刷新后重试')
    load()
  } finally {
    operatingId.value = ''
    operatingAction.value = ''
  }
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="任务管理"
      subtitle="下发任务、查看接收与提交统计；统计口径中“待提交”已包含逾期未提交，勿再单独相加"
    >
      <el-button type="primary" :icon="Plus" @click="goCreate">下发任务</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="任务状态">
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 160px" @change="handleSearch">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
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
        <span>共 {{ total }} 个任务；列表只支持按状态筛选</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无任务">
        <el-button type="primary" :icon="Plus" @click="goCreate">下发任务</el-button>
      </EmptyState>
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column label="标题" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="goDetail(row)">
              {{ displayText(row.title) }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="TASK_STATUS_LABEL"
              :type-map="TASK_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="材料要求" width="130">
          <template #default="{ row }">{{ materialText(row) }}</template>
        </el-table-column>
        <el-table-column label="接收范围" width="150">
          <template #default="{ row }">{{ scopeText(row) }}</template>
        </el-table-column>
        <el-table-column label="截止时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.deadline) }}</template>
        </el-table-column>
        <el-table-column label="接收 / 待提交（含逾期）" width="190">
          <template #default="{ row }">
            <div>{{ displayText(row.receiverCount, '0') }} / {{ displayText(row.waitSubmitCount, '0') }}</div>
            <div class="admin-text-muted" style="font-size: 12px">
              其中逾期 {{ displayText(row.pendingOverdueCount, '0') }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="已提交 / 通过 / 驳回" width="180">
          <template #default="{ row }">
            {{ displayText(row.submittedCount, '0') }} /
            {{ displayText(row.approvedCount, '0') }} /
            {{ displayText(row.rejectedCount, '0') }}
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.publishTime) }}</template>
        </el-table-column>
        <el-table-column prop="publisherName" label="发布人" width="110" show-overflow-tooltip />
        <el-table-column label="操作" width="260" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goDetail(row)">详情</el-button>
            <el-button type="primary" link @click="goReceivers(row)">接收情况</el-button>
            <el-button
              v-if="row.status === 'PUBLISHED'"
              type="warning"
              link
              :loading="operatingId === String(row.id) && operatingAction === 'remind'"
              @click="handleRemind(row)"
            >
              催办
            </el-button>
            <el-button
              v-if="row.status === 'PUBLISHED'"
              type="danger"
              link
              :loading="operatingId === String(row.id) && operatingAction === 'close'"
              @click="handleClose(row)"
            >
              关闭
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
