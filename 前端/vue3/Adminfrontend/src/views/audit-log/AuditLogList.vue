<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { CopyDocument, Download, Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import ReasonConfirmDialog from '@/components/ReasonConfirmDialog.vue'
import { usePagedList } from '@/composables/usePagedList'
import { useAuthStore } from '@/stores/auth'
import { exportAuditLogs, fetchAuditLogs } from '@/api/auditLog'
import {
  AUDIT_ACTION_LABEL,
  AUDIT_LOG_RESULT_LABEL,
  AUDIT_LOG_RESULT_TAG_TYPE,
  AUDIT_MODULE_LABEL,
  AUDIT_OBJECT_TYPE_LABEL,
  AUDIT_OPERATOR_ROLE_LABEL,
  toSelectOptions,
} from '@/constants/enums'
import { copyText } from '@/utils/clipboard'
import { saveBlob } from '@/utils/download'
import { displayText, formatDateTime } from '@/utils/format'
import { formatSnapshot } from '@/utils/snapshot'

const auth = useAuthStore()

const moduleOptions = toSelectOptions(AUDIT_MODULE_LABEL)
const objectTypeOptions = toSelectOptions(AUDIT_OBJECT_TYPE_LABEL)

const filters = reactive({
  module: '',
  objectType: '',
  objectId: '',
  operatorId: '',
  dateRange: [],
})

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
} = usePagedList(fetchAuditLogs, {
  getParams: () => ({
    module: filters.module || undefined,
    objectType: filters.objectType || undefined,
    objectId: filters.objectId.trim() || undefined,
    operatorId: filters.operatorId.trim() || undefined,
    start: filters.dateRange?.[0] || undefined,
    end: filters.dateRange?.[1] || undefined,
  }),
})

const snapshotDrawer = ref(false)
const activeRecord = ref(null)

const beforeSnapshot = computed(() => formatSnapshot(activeRecord.value?.beforeSnapshot))
const afterSnapshot = computed(() => formatSnapshot(activeRecord.value?.afterSnapshot))

function handleSearch() {
  search()
}

function handleReset() {
  filters.module = ''
  filters.objectType = ''
  filters.objectId = ''
  filters.operatorId = ''
  filters.dateRange = []
  search()
}

function fillCurrentOperator() {
  filters.operatorId = String(auth.adminId || '')
  handleSearch()
}

function openSnapshot(row) {
  activeRecord.value = row
  snapshotDrawer.value = true
}

function operatorLabel(row) {
  if (row.operatorName) return row.operatorName
  if (row.operatorRole === 'SYSTEM') return '系统'
  if (row.operatorRole === 'ANONYMOUS') return '匿名登录'
  if (row.operatorId) return `管理员 #${row.operatorId}`
  return '—'
}

function objectLabel(row) {
  const type = AUDIT_OBJECT_TYPE_LABEL[row.objectType] || row.objectType
  if (!type && !row.objectId) return '—'
  return row.objectId ? `${type || ''} #${row.objectId}` : displayText(type)
}

function hasSnapshot(row) {
  return Boolean(row?.beforeSnapshot || row?.afterSnapshot)
}

// ===================== 导出 =====================
const exportDialog = ref(false)
const exportSubmitting = ref(false)

function exportParams() {
  return {
    module: filters.module || undefined,
    objectType: filters.objectType || undefined,
    objectId: filters.objectId.trim() || undefined,
    operatorId: filters.operatorId.trim() || undefined,
    start: filters.dateRange?.[0] || undefined,
    end: filters.dateRange?.[1] || undefined,
  }
}

async function submitExport(reason) {
  exportSubmitting.value = true
  try {
    const blob = await exportAuditLogs(exportParams(), reason, { silentError: true })
    saveBlob(blob, 'audit-logs.csv')
    ElMessage.success('审计日志已导出')
  } finally {
    exportSubmitting.value = false
  }
}

async function copySnapshot(text) {
  const ok = await copyText(text || '')
  if (ok) ElMessage.success('已复制')
  else ElMessage.error('复制失败，请手动选择文本复制')
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="审计日志"
      subtitle="只读查询；快照中的敏感字段已由后端与前端双层掩码；导出为敏感操作，需填写理由"
    >
      <el-button :icon="Download" @click="exportDialog = true">导出审计日志</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="模块">
          <el-select v-model="filters.module" placeholder="全部模块" clearable style="width: 160px" @change="handleSearch">
            <el-option v-for="item in moduleOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="对象类型">
          <el-select v-model="filters.objectType" placeholder="全部类型" clearable style="width: 140px" @change="handleSearch">
            <el-option v-for="item in objectTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="对象 ID">
          <el-input
            v-model="filters.objectId"
            placeholder="对象 ID（字符串）"
            clearable
            style="width: 190px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="操作人 ID">
          <el-input
            v-model="filters.operatorId"
            placeholder="操作人 ID（字符串）"
            clearable
            style="width: 190px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="操作时间">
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
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          <el-button @click="fillCurrentOperator">筛选我的操作</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 条审计记录</span>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无审计日志" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ operatorLabel(row) }}</template>
        </el-table-column>
        <el-table-column label="角色" width="90" align="center">
          <template #default="{ row }">
            {{ AUDIT_OPERATOR_ROLE_LABEL[row.operatorRole] || displayText(row.operatorRole) }}
          </template>
        </el-table-column>
        <el-table-column label="模块" width="120" align="center">
          <template #default="{ row }">{{ AUDIT_MODULE_LABEL[row.module] || displayText(row.module) }}</template>
        </el-table-column>
        <el-table-column label="动作" width="110" align="center">
          <template #default="{ row }">{{ AUDIT_ACTION_LABEL[row.action] || displayText(row.action) }}</template>
        </el-table-column>
        <el-table-column label="对象" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ objectLabel(row) }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.result"
              :map="AUDIT_LOG_RESULT_LABEL"
              :type-map="AUDIT_LOG_RESULT_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" width="130" />
        <el-table-column label="操作理由" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.reason) }}</template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.failReason) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="hasSnapshot(row)"
              type="primary"
              link
              @click="openSnapshot(row)"
            >
              查看快照
            </el-button>
            <span v-else class="admin-text-muted">无快照</span>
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

    <el-drawer
      v-model="snapshotDrawer"
      size="55%"
      destroy-on-close
      :title="activeRecord ? `审计快照 · ${activeRecord.id}` : '审计快照'"
    >
      <template v-if="activeRecord">
        <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
          <el-descriptions-item label="操作人">{{ operatorLabel(activeRecord) }}</el-descriptions-item>
          <el-descriptions-item label="操作时间">{{ formatDateTime(activeRecord.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="模块">
            {{ AUDIT_MODULE_LABEL[activeRecord.module] || displayText(activeRecord.module) }}
          </el-descriptions-item>
          <el-descriptions-item label="动作">
            {{ AUDIT_ACTION_LABEL[activeRecord.action] || displayText(activeRecord.action) }}
          </el-descriptions-item>
          <el-descriptions-item label="对象" :span="2">{{ objectLabel(activeRecord) }}</el-descriptions-item>
          <el-descriptions-item label="操作理由" :span="2">{{ displayText(activeRecord.reason) }}</el-descriptions-item>
          <el-descriptions-item label="失败原因" :span="2">{{ displayText(activeRecord.failReason) }}</el-descriptions-item>
        </el-descriptions>

        <div class="snapshot-block">
          <div class="snapshot-block__head">
            <span class="admin-section-title" style="margin: 0">变更前快照</span>
            <el-button
              v-if="!beforeSnapshot.empty"
              size="small"
              :icon="CopyDocument"
              @click="copySnapshot(beforeSnapshot.text)"
            >
              复制
            </el-button>
          </div>
          <el-empty v-if="beforeSnapshot.empty" description="无变更前快照" :image-size="60" />
          <template v-else>
            <el-alert
              v-if="!beforeSnapshot.valid"
              type="warning"
              :closable="false"
              show-icon
              title="快照不是合法 JSON，以下为原文"
              style="margin-bottom: 8px"
            />
            <pre class="admin-pre">{{ beforeSnapshot.text }}</pre>
          </template>
        </div>

        <div class="snapshot-block">
          <div class="snapshot-block__head">
            <span class="admin-section-title" style="margin: 0">变更后快照</span>
            <el-button
              v-if="!afterSnapshot.empty"
              size="small"
              :icon="CopyDocument"
              @click="copySnapshot(afterSnapshot.text)"
            >
              复制
            </el-button>
          </div>
          <el-empty v-if="afterSnapshot.empty" description="无变更后快照" :image-size="60" />
          <template v-else>
            <el-alert
              v-if="!afterSnapshot.valid"
              type="warning"
              :closable="false"
              show-icon
              title="快照不是合法 JSON，以下为原文"
              style="margin-bottom: 8px"
            />
            <pre class="admin-pre">{{ afterSnapshot.text }}</pre>
          </template>
        </div>
      </template>
      <el-empty v-else description="请选择一条日志" />
    </el-drawer>

    <ReasonConfirmDialog
      v-model="exportDialog"
      title="导出审计日志"
      message="将按当前筛选条件导出审计日志 CSV（最多 10000 条，敏感字段已掩码）。导出属于敏感操作，将记入审计日志。"
      confirm-text="导出"
      reason-label="导出理由"
      reason-placeholder="例如：安全审计"
      :loading="exportSubmitting"
      :submit-handler="submitExport"
    />
  </div>
</template>

<style scoped>
.snapshot-block {
  margin-bottom: 20px;
}

.snapshot-block__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
</style>
