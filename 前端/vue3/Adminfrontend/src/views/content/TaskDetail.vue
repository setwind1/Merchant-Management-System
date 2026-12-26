<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import StatusTag from '@/components/StatusTag.vue'
import { closeTask, fetchTaskDetail, remindTask } from '@/api/content'
import { useDictStore } from '@/stores/dict'
import {
  MATERIAL_TYPE_LABEL,
  SCOPE_TYPE_LABEL,
  TASK_STATUS_LABEL,
  TASK_STATUS_TAG_TYPE,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const dict = useDictStore()

const loading = ref(false)
const error = ref('')
const task = ref(null)
const operating = ref('')

const taskId = computed(() => String(route.params.taskId || ''))

async function load() {
  if (!taskId.value) return
  loading.value = true
  error.value = ''
  try {
    task.value = await fetchTaskDetail(taskId.value, { silentError: true })
  } catch (err) {
    task.value = null
    error.value = err?.message || '任务详情加载失败'
  } finally {
    loading.value = false
  }
}

watch(taskId, (id) => {
  if (id) load()
}, { immediate: true })

dict.ensure('MERCHANT_CATEGORY').catch(() => {})

const scopeText = computed(() => {
  const row = task.value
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

const materialText = computed(() => {
  const parts = String(task.value?.materialType || '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
  return parts.map((part) => MATERIAL_TYPE_LABEL[part] || part).join('、') || '—'
})

function goBack() {
  router.push('/content/tasks')
}

function goReceivers() {
  router.push(`/content/tasks/${encodeURIComponent(taskId.value)}/receivers`)
}

async function handleRemind() {
  const row = task.value
  if (!row) return
  try {
    await ElMessageBox.confirm(
      `将向任务「${row.title}」中尚未提交的商家发送催办提醒（当前待提交 ${displayText(row.waitSubmitCount, '0')} 家，其中逾期 ${displayText(row.pendingOverdueCount, '0')} 家）。\n已提交、已通过、已驳回的接收者不会收到催办。确定发送吗？`,
      '一键催办',
      { type: 'info', confirmButtonText: '发送催办', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  operating.value = 'remind'
  try {
    const count = await remindTask(row.id)
    ElMessage.success(`已发送催办 ${displayText(count, '0')} 条`)
    await load()
  } catch (err) {
    ElMessage.error(err?.message || '催办失败，请刷新后重试')
    await load()
  } finally {
    operating.value = ''
  }
}

async function handleClose() {
  const row = task.value
  if (!row) return
  try {
    await ElMessageBox.confirm(
      `关闭任务「${row.title}」后，商家端不再接收新提交，已提交的记录仍可审核。\n确定关闭该任务吗？`,
      '关闭任务',
      { type: 'warning', confirmButtonText: '确认关闭', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  operating.value = 'close'
  try {
    await closeTask(row.id)
    ElMessage.success('任务已关闭')
    await load()
  } catch (err) {
    ElMessage.error(err?.message || '关闭失败，请刷新后重试')
    await load()
  } finally {
    operating.value = ''
  }
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="task ? `任务详情 · ${task.title}` : '任务详情'">
      <template #subtitle>
        <span v-if="task">任务 ID：<span class="admin-mono">{{ displayText(task.id) }}</span></span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回任务列表</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <template v-if="task">
        <div class="admin-card">
          <div class="task-head">
            <div class="task-head__left">
              <StatusTag :value="task.status" :map="TASK_STATUS_LABEL" :type-map="TASK_STATUS_TAG_TYPE" />
              <span class="admin-text-muted">截止时间：{{ formatDateTime(task.deadline) }}</span>
            </div>
            <div class="task-head__actions">
              <el-button @click="goReceivers">查看接收情况</el-button>
              <el-button
                v-if="task.status === 'PUBLISHED'"
                type="warning"
                plain
                :loading="operating === 'remind'"
                @click="handleRemind"
              >
                一键催办
              </el-button>
              <el-button
                v-if="task.status === 'PUBLISHED'"
                type="danger"
                :loading="operating === 'close'"
                @click="handleClose"
              >
                关闭任务
              </el-button>
            </div>
          </div>

          <el-descriptions :column="3" border>
            <el-descriptions-item label="任务标题" :span="3">{{ displayText(task.title) }}</el-descriptions-item>
            <el-descriptions-item label="接收范围" :span="2">{{ scopeText }}</el-descriptions-item>
            <el-descriptions-item label="材料要求">{{ materialText }}</el-descriptions-item>
            <el-descriptions-item label="发布时间">{{ formatDateTime(task.publishTime) }}</el-descriptions-item>
            <el-descriptions-item label="截止时间">{{ formatDateTime(task.deadline) }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(task.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="发布人">{{ displayText(task.publisherName) }}</el-descriptions-item>
            <el-descriptions-item label="任务 ID">
              <span class="admin-mono">{{ displayText(task.id) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="接收商家数">{{ displayText(task.receiverCount, '0') }}</el-descriptions-item>
            <el-descriptions-item label="要求说明" :span="3">
              <div class="task-requirement">{{ displayText(task.requirement) }}</div>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="admin-card">
          <div class="admin-section-title">提交统计</div>
          <div class="task-stats">
            <div class="task-stats__item">
              <div class="task-stats__label">接收商家</div>
              <div class="task-stats__value">{{ displayText(task.receiverCount, '0') }}</div>
            </div>
            <div class="task-stats__item">
              <div class="task-stats__label">待提交（含逾期）</div>
              <div class="task-stats__value">{{ displayText(task.waitSubmitCount, '0') }}</div>
              <div class="task-stats__sub">
                未逾期 {{ displayText(task.pendingNotOverdueCount, '0') }} / 已逾期
                {{ displayText(task.pendingOverdueCount, '0') }}
              </div>
            </div>
            <div class="task-stats__item">
              <div class="task-stats__label">已提交待审核</div>
              <div class="task-stats__value">{{ displayText(task.submittedCount, '0') }}</div>
            </div>
            <div class="task-stats__item">
              <div class="task-stats__label">已通过</div>
              <div class="task-stats__value">{{ displayText(task.approvedCount, '0') }}</div>
            </div>
            <div class="task-stats__item">
              <div class="task-stats__label">已驳回</div>
              <div class="task-stats__value">{{ displayText(task.rejectedCount, '0') }}</div>
            </div>
          </div>
          <div class="admin-text-muted" style="margin-top: 12px; font-size: 12px">
            统计口径：“待提交”包含已逾期；接收商家 = 待提交 + 已提交待审核 + 已通过 + 已驳回。
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.task-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.task-head__left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.task-head__actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.task-requirement {
  white-space: pre-wrap;
  line-height: 1.8;
  word-break: break-word;
}

.task-stats {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 12px;
}

.task-stats__item {
  padding: 12px;
  background: #f5f7fa;
  border-radius: 6px;
}

.task-stats__label {
  font-size: 12px;
  color: #909399;
  margin-bottom: 6px;
}

.task-stats__value {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  line-height: 1.2;
}

.task-stats__sub {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
}
</style>
