<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'
import StatusTag from '@/components/StatusTag.vue'
import PrivateImage from '@/components/PrivateImage.vue'
import ReviewDialog from '@/components/ReviewDialog.vue'
import {
  fetchTaskReceiverDetail,
  reviewTaskSubmission,
} from '@/api/content'
import {
  ERROR_CODES,
  MATERIAL_TYPE_LABEL,
  REVIEW_RESULT_LABEL,
  REVIEW_RESULT_TAG_TYPE,
  TASK_RECEIVER_STATUS_LABEL,
  TASK_RECEIVER_STATUS_TAG_TYPE,
  TASK_STATUS_LABEL,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const error = ref('')
const detail = ref(null)
const reviewVisible = ref(false)

const taskId = computed(() => String(route.params.taskId || ''))
const receiverId = computed(() => String(route.params.receiverId || ''))
const submissions = computed(() => detail.value?.submissions || [])
const latestSubmission = computed(() => {
  if (submissions.value.length === 0) return null
  return [...submissions.value].sort((a, b) => (b.submitNo ?? 0) - (a.submitNo ?? 0))[0]
})

const materialText = computed(() => {
  const parts = String(detail.value?.taskMaterialType || '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
  return parts.map((part) => MATERIAL_TYPE_LABEL[part] || part).join('、') || '—'
})

const canReview = computed(() => {
  const row = detail.value
  if (!row) return false
  if (row.receiverStatus !== 'SUBMITTED') return false
  if (latestSubmission.value?.reviewResult) return false
  return row.taskStatus === 'PUBLISHED' || row.taskStatus === 'CLOSED'
})

const reviewDisabledReason = computed(() => {
  const row = detail.value
  if (!row) return ''
  if (row.receiverStatus === 'APPROVED' || row.receiverStatus === 'REJECTED') return '该提交已审核'
  if (row.receiverStatus === 'WAIT_SUBMIT') return '商家尚未提交'
  if (latestSubmission.value?.reviewResult) return '最新一次提交已审核'
  if (row.taskStatus !== 'PUBLISHED' && row.taskStatus !== 'CLOSED') return '当前任务状态不可审核'
  return ''
})

async function load() {
  if (!taskId.value || !receiverId.value) return
  loading.value = true
  error.value = ''
  try {
    detail.value = await fetchTaskReceiverDetail(taskId.value, receiverId.value, { silentError: true })
  } catch (err) {
    detail.value = null
    error.value = err?.message || '提交详情加载失败'
  } finally {
    loading.value = false
  }
}

watch([taskId, receiverId], ([task, receiver]) => {
  if (task && receiver) load()
}, { immediate: true })

function goBack() {
  router.push(`/content/tasks/${encodeURIComponent(taskId.value)}/receivers`)
}

function goTask() {
  router.push(`/content/tasks/${encodeURIComponent(taskId.value)}`)
}

function openReview() {
  if (!canReview.value) {
    ElMessage.warning(reviewDisabledReason.value || '当前提交不可审核')
    return
  }
  reviewVisible.value = true
}

async function submitReview({ pass, opinion }) {
  try {
    await reviewTaskSubmission(
      taskId.value,
      receiverId.value,
      { pass, opinion: opinion || undefined },
      { silentError: true },
    )
  } catch (error) {
    // 状态冲突（60005）时刷新详情，弹窗保留错误提示
    if (error?.code === ERROR_CODES.TASK_REVIEW_NOT_ALLOWED) {
      await load()
    }
    throw error
  }
}

async function handleReviewed(result) {
  ElMessage.success(result.pass ? '审核已通过' : '已驳回该提交，商家可重新提交')
  await load()
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="detail ? `任务提交 · ${detail.shopName || detail.taskTitle || ''}` : '任务提交审核'">
      <template #subtitle>
        <span v-if="detail">
          接收记录 ID：<span class="admin-mono">{{ receiverId }}</span>
          · 任务 ID：<span class="admin-mono">{{ displayText(detail.taskId) }}</span>
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回接收情况</el-button>
      <el-button @click="goTask">任务详情</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <template v-if="detail">
        <div class="admin-card">
          <div class="receiver-head">
            <div class="receiver-head__left">
              <StatusTag
                :value="detail.receiverStatus"
                :map="TASK_RECEIVER_STATUS_LABEL"
                :type-map="TASK_RECEIVER_STATUS_TAG_TYPE"
              />
              <el-tag v-if="detail.overdue" type="danger" size="small">已逾期</el-tag>
              <span class="admin-text-muted">任务状态：{{ TASK_STATUS_LABEL[detail.taskStatus] || detail.taskStatus }}</span>
            </div>
            <div class="receiver-head__actions">
              <el-button
                type="primary"
                :disabled="!canReview"
                :title="canReview ? '' : reviewDisabledReason"
                @click="openReview"
              >
                审核最新提交
              </el-button>
              <span v-if="!canReview" class="admin-text-muted">{{ reviewDisabledReason }}</span>
            </div>
          </div>

          <el-descriptions :column="3" border>
            <el-descriptions-item label="任务标题" :span="3">{{ displayText(detail.taskTitle) }}</el-descriptions-item>
            <el-descriptions-item label="材料要求">{{ materialText }}</el-descriptions-item>
            <el-descriptions-item label="任务截止时间">{{ formatDateTime(detail.taskDeadline) }}</el-descriptions-item>
            <el-descriptions-item label="接收商家">{{ displayText(detail.shopName) }}</el-descriptions-item>
            <el-descriptions-item label="提交次数">{{ displayText(detail.submitCount, '0') }}</el-descriptions-item>
            <el-descriptions-item label="最近提交时间">{{ formatDateTime(detail.lastSubmitTime) }}</el-descriptions-item>
            <el-descriptions-item label="审核人 ID">
              <span class="admin-mono">{{ displayText(detail.reviewerId) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="审核时间">{{ formatDateTime(detail.reviewTime) }}</el-descriptions-item>
            <el-descriptions-item label="任务要求" :span="3">
              <div class="receiver-requirement">{{ displayText(detail.taskRequirement) }}</div>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="admin-card">
          <div class="admin-section-title">提交记录（最新一次可审核，历史记录只读）</div>
          <EmptyState
            v-if="submissions.length === 0"
            description="商家尚未提交任何材料"
          />
          <div v-else class="admin-stack">
            <el-card
              v-for="item in [...submissions].sort((a, b) => (b.submitNo ?? 0) - (a.submitNo ?? 0))"
              :key="item.submitNo"
              shadow="never"
            >
              <template #header>
                <div class="submission-head">
                  <span>
                    第 {{ item.submitNo }} 次提交
                    <span class="admin-text-muted">· {{ formatDateTime(item.submitTime) }}</span>
                    <el-tag
                      v-if="item === latestSubmission"
                      type="primary"
                      size="small"
                      effect="plain"
                      style="margin-left: 8px"
                    >
                      最新一次
                    </el-tag>
                  </span>
                  <StatusTag
                    v-if="item.reviewResult"
                    :value="item.reviewResult"
                    :map="REVIEW_RESULT_LABEL"
                    :type-map="REVIEW_RESULT_TAG_TYPE"
                  />
                  <el-tag v-else type="info" size="small">未审核</el-tag>
                </div>
              </template>

              <div class="submission-content">
                <div class="submission-label">提交说明</div>
                <div class="submission-text">{{ displayText(item.content) }}</div>
                <template v-if="item.fileIds && item.fileIds.length">
                  <div class="submission-label">提交附件</div>
                  <div class="submission-files">
                    <PrivateImage
                      v-for="fileId in item.fileIds"
                      :key="fileId"
                      :file-id="fileId"
                      :width="96"
                      :height="96"
                    />
                  </div>
                </template>
                <p v-else class="admin-text-muted" style="margin: 8px 0 0">本次提交无附件</p>
                <template v-if="item.reviewResult">
                  <div class="submission-label">审核意见</div>
                  <div class="submission-text">{{ displayText(item.reviewOpinion, '（无）') }}</div>
                  <div class="admin-text-muted" style="font-size: 12px">
                    审核时间：{{ formatDateTime(item.reviewTime) }}
                  </div>
                </template>
              </div>
            </el-card>
          </div>
        </div>
      </template>
    </div>

    <ReviewDialog
      v-model="reviewVisible"
      title="审核任务提交"
      :description="`仅审核最新一次提交（第 ${latestSubmission?.submitNo ?? '-'} 次）。通过后该商家状态变为已通过；驳回后商家可重新提交。`"
      :pass-tip="'通过后将写入审核结果，商家可在任务中查看。'"
      :reject-tip="'驳回后商家需要重新提交材料，请写明需要补充或修改的内容。'"
      :submit-handler="submitReview"
      @confirmed="handleReviewed"
    />
  </div>
</template>

<style scoped>
.receiver-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.receiver-head__left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.receiver-head__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.receiver-requirement {
  white-space: pre-wrap;
  line-height: 1.8;
  word-break: break-word;
}

.submission-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.submission-label {
  margin: 12px 0 4px;
  font-size: 12px;
  color: #909399;
}

.submission-label:first-child {
  margin-top: 0;
}

.submission-text {
  white-space: pre-wrap;
  line-height: 1.7;
  word-break: break-word;
  color: #303133;
}

.submission-files {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
