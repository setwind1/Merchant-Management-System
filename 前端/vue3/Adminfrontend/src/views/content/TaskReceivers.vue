<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import PrivateImage from '@/components/PrivateImage.vue'
import { fetchTaskDetail, fetchTaskReceivers } from '@/api/content'
import {
  REVIEW_RESULT_LABEL,
  REVIEW_RESULT_TAG_TYPE,
  TASK_RECEIVER_STATUS_LABEL,
  TASK_RECEIVER_STATUS_TAG_TYPE,
  TASK_STATUS_LABEL,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const taskId = computed(() => String(route.params.taskId || ''))
const task = ref(null)
const taskLoading = ref(false)

const page = ref(1)
const size = ref(10)
const total = ref(0)
const list = ref([])
const loading = ref(false)
const error = ref('')
const loaded = ref(false)

async function loadTask() {
  if (!taskId.value) return
  taskLoading.value = true
  try {
    task.value = await fetchTaskDetail(taskId.value, { silentError: true })
  } catch {
    task.value = null
  } finally {
    taskLoading.value = false
  }
}

let requestSeq = 0
async function load() {
  if (!taskId.value) return
  const seq = ++requestSeq
  loading.value = true
  error.value = ''
  try {
    const data = await fetchTaskReceivers(
      taskId.value,
      { page: page.value, size: size.value },
      { silentError: true },
    )
    if (seq !== requestSeq) return
    list.value = Array.isArray(data?.list) ? data.list : []
    const nextTotal = Number(data?.total)
    total.value = Number.isFinite(nextTotal) ? nextTotal : 0
    loaded.value = true
  } catch (err) {
    if (seq !== requestSeq) return
    list.value = []
    total.value = 0
    loaded.value = true
    error.value = err?.message || '任务接收情况加载失败'
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

watch(
  taskId,
  (id) => {
    if (!id) return
    page.value = 1
    load()
    loadTask()
  },
  { immediate: true },
)

watch([page, size], () => load())

function setPage(value) {
  if (value === page.value) return
  page.value = value
}

function setSize(value) {
  if (value === size.value) return
  size.value = value
  page.value = 1
}

function goBack() {
  router.push('/content/tasks')
}

function goTask() {
  router.push(`/content/tasks/${encodeURIComponent(taskId.value)}`)
}

function goReceiver(row) {
  router.push(
    `/content/tasks/${encodeURIComponent(taskId.value)}/receivers/${encodeURIComponent(row.receiverId)}`,
  )
}

function canReview(row) {
  const taskStatus = task.value?.status
  return (
    row.status === 'SUBMITTED' &&
    !row.latestSubmission?.reviewResult &&
    (taskStatus === 'PUBLISHED' || taskStatus === 'CLOSED')
  )
}

function reviewState(row) {
  if (row.latestSubmission?.reviewResult) return REVIEW_RESULT_LABEL[row.latestSubmission.reviewResult]
  if (row.status === 'SUBMITTED') return '待审核'
  if (row.status === 'WAIT_SUBMIT') return row.overdue ? '逾期未提交' : '未提交'
  return '—'
}

void REVIEW_RESULT_TAG_TYPE
</script>

<template>
  <div class="admin-page">
    <PageHeader
      :title="task ? `任务接收情况 · ${task.title}` : '任务接收情况'"
      :subtitle="task ? `任务状态：${TASK_STATUS_LABEL[task.status] || task.status} · 截止时间：${formatDateTime(task.deadline)}` : ''"
    >
      <el-button :icon="ArrowLeft" @click="goBack">返回任务列表</el-button>
      <el-button @click="goTask">任务详情</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 个接收商家；审核仅针对最新一次提交</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无接收记录" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="receiverId">
        <el-table-column label="商家" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.shopName || `商家 #${displayText(row.merchantId)}` }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="TASK_RECEIVER_STATUS_LABEL"
              :type-map="TASK_RECEIVER_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="提交次数" width="90" align="center">
          <template #default="{ row }">{{ displayText(row.submitCount, '0') }}</template>
        </el-table-column>
        <el-table-column label="最近提交" width="170">
          <template #default="{ row }">{{ formatDateTime(row.lastSubmitTime) }}</template>
        </el-table-column>
        <el-table-column label="是否逾期" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.overdue" type="danger" size="small">逾期</el-tag>
            <span v-else class="admin-text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="提交内容摘要" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.latestSubmission?.content) }}</template>
        </el-table-column>
        <el-table-column label="提交材料" width="140">
          <template #default="{ row }">
            <template v-if="row.latestSubmission?.fileIds?.length">
              <div class="receiver-files">
                <PrivateImage
                  v-for="fileId in row.latestSubmission.fileIds.slice(0, 3)"
                  :key="fileId"
                  :file-id="fileId"
                  :width="36"
                  :height="36"
                  :preview="false"
                />
                <span v-if="row.latestSubmission.fileIds.length > 3" class="admin-text-muted">
                  +{{ row.latestSubmission.fileIds.length - 3 }}
                </span>
              </div>
            </template>
            <span v-else class="admin-text-muted">{{ row.latestSubmission ? '无附件' : '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="审核情况" width="110" align="center">
          <template #default="{ row }">
            <StatusTag
              v-if="row.latestSubmission?.reviewResult"
              :value="row.latestSubmission.reviewResult"
              :map="REVIEW_RESULT_LABEL"
              :type-map="REVIEW_RESULT_TAG_TYPE"
            />
            <span v-else class="admin-text-muted">{{ reviewState(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="审核时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.reviewTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goReceiver(row)">
              {{ canReview(row) ? '查看 / 审核' : '查看提交' }}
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

<style scoped>
.receiver-files {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
</style>
