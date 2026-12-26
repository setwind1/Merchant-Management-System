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
import { fetchRectificationDetail, reviewRectification } from '@/api/inspection'
import {
  RECTIFICATION_SOURCE_LABEL,
  RECTIFICATION_STATUS_LABEL,
  RECTIFICATION_STATUS_TAG_TYPE,
  REVIEW_RESULT_LABEL,
  REVIEW_RESULT_TAG_TYPE,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const error = ref('')
const detail = ref(null)
const reviewVisible = ref(false)

const rectificationId = computed(() => String(route.params.id || ''))
const submissions = computed(() => detail.value?.submissions || [])
const canReview = computed(() => detail.value?.status === 'WAIT_REVIEW')

async function load() {
  if (!rectificationId.value) return
  loading.value = true
  error.value = ''
  try {
    detail.value = await fetchRectificationDetail(rectificationId.value, { silentError: true })
  } catch (err) {
    detail.value = null
    error.value = err?.message || '整改任务加载失败'
  } finally {
    loading.value = false
  }
}

watch(rectificationId, (id) => {
  if (id) load()
}, { immediate: true })

function goBack() {
  router.push('/inspection/rectifications')
}

function openReview() {
  if (!canReview.value) {
    ElMessage.warning('仅待复核的整改任务可以复核')
    return
  }
  reviewVisible.value = true
}

async function submitReview({ pass, opinion }) {
  try {
    await reviewRectification(
      rectificationId.value,
      { pass, opinion: opinion || undefined },
      { silentError: true },
    )
  } catch (err) {
    // 状态已变化（40008）时刷新详情，让页面显示最新状态
    if (err?.code === 40008) {
      await load()
    }
    throw err
  }
}

async function handleReviewed(result) {
  ElMessage.success(
    result.pass ? '复核通过，整改任务已闭环' : '已退回整改，商家需在新的 7 天期限内重新提交',
  )
  await load()
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="detail ? `整改任务 · ${detail.shopName || ''}` : '整改复核'">
      <template #subtitle>
        <span v-if="detail">
          整改任务 ID：<span class="admin-mono">{{ displayText(detail.id) }}</span>
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回整改任务</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <template v-if="detail">
        <div class="admin-card">
          <div class="rectification-head">
            <div class="rectification-head__left">
              <StatusTag
                :value="detail.status"
                :map="RECTIFICATION_STATUS_LABEL"
                :type-map="RECTIFICATION_STATUS_TAG_TYPE"
              />
              <el-tag type="info" size="small">
                来源：{{ RECTIFICATION_SOURCE_LABEL[detail.sourceType] || detail.sourceType }}
              </el-tag>
              <span class="admin-text-muted">
                截止时间：{{ formatDateTime(detail.deadline) }}
              </span>
            </div>
            <el-button
              v-if="canReview"
              type="primary"
              @click="openReview"
            >
              复核整改
            </el-button>
          </div>

          <el-descriptions :column="3" border>
            <el-descriptions-item label="商家">
              {{ detail.shopName || `商家 #${displayText(detail.merchantId)}` }}
            </el-descriptions-item>
            <el-descriptions-item label="来源记录 ID">
              <span class="admin-mono">{{ displayText(detail.sourceId) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="提交次数">
              {{ displayText(detail.submitCount, '0') }}（退回 {{ displayText(detail.rejectCount, '0') }} 次）
            </el-descriptions-item>
            <el-descriptions-item label="最近提交时间">{{ formatDateTime(detail.lastSubmitTime) }}</el-descriptions-item>
            <el-descriptions-item label="问题描述" :span="3">
              <span style="white-space: pre-wrap">{{ displayText(detail.problemDesc) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="整改要求" :span="3">
              <span style="white-space: pre-wrap">{{ displayText(detail.requirement) }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="admin-card">
          <div class="admin-section-title">提交记录</div>
          <EmptyState
            v-if="submissions.length === 0"
            description="商家尚未提交整改材料"
          />
          <div v-else class="admin-stack">
            <el-card
              v-for="item in [...submissions].sort((a, b) => (a.submitNo ?? 0) - (b.submitNo ?? 0))"
              :key="item.submitNo"
              shadow="never"
            >
              <template #header>
                <div class="rectification-submission__head">
                  <span>
                    第 {{ item.submitNo }} 次提交
                    <span class="admin-text-muted">· {{ formatDateTime(item.submitTime) }}</span>
                  </span>
                  <StatusTag
                    v-if="item.reviewResult"
                    :value="item.reviewResult"
                    :map="REVIEW_RESULT_LABEL"
                    :type-map="REVIEW_RESULT_TAG_TYPE"
                  />
                  <el-tag v-else type="info" size="small">未复核</el-tag>
                </div>
              </template>

              <div class="rectification-submission__content">
                <div class="rectification-submission__label">整改说明</div>
                <div class="rectification-submission__text">{{ displayText(item.content) }}</div>

                <template v-if="item.fileIds && item.fileIds.length">
                  <div class="rectification-submission__label">整改材料</div>
                  <div class="rectification-submission__files">
                    <PrivateImage
                      v-for="fileId in item.fileIds"
                      :key="fileId"
                      :file-id="fileId"
                      :width="96"
                      :height="96"
                    />
                  </div>
                </template>
                <p v-else class="admin-text-muted" style="margin: 8px 0 0">本次提交未上传材料</p>

                <template v-if="item.reviewResult">
                  <div class="rectification-submission__label">复核意见</div>
                  <div class="rectification-submission__text">
                    {{ displayText(item.reviewOpinion, '（无）') }}
                  </div>
                  <div class="admin-text-muted" style="font-size: 12px">
                    复核时间：{{ formatDateTime(item.reviewTime) }}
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
      title="复核整改"
      description="复核针对最新一次提交。通过后整改任务闭环（来源为巡检时计划同步闭环）；退回后商家需在重新计算的 7 天期限内再次提交。"
      pass-label="复核通过"
      reject-label="退回整改"
      pass-tip="通过后整改任务关闭，并通知商家整改已通过。"
      reject-tip="退回时必须填写意见，商家会看到退回原因。"
      :submit-handler="submitReview"
      @confirmed="handleReviewed"
    />
  </div>
</template>

<style scoped>
.rectification-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.rectification-head__left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.rectification-submission__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.rectification-submission__label {
  margin: 12px 0 4px;
  font-size: 12px;
  color: #909399;
}

.rectification-submission__label:first-child {
  margin-top: 0;
}

.rectification-submission__text {
  white-space: pre-wrap;
  line-height: 1.7;
  word-break: break-word;
  color: #303133;
}

.rectification-submission__files {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
