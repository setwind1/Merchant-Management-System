<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Refresh, View } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import StatusTag from '@/components/StatusTag.vue'
import PrivateImage from '@/components/PrivateImage.vue'
import OrderDetailPanel from '@/components/OrderDetailPanel.vue'
import {
  acceptComplaint,
  fetchComplaintDetail,
  fetchComplaintOrder,
  handleComplaint,
  reviewComplaintAppeal,
} from '@/api/complaint'
import {
  COMPLAINT_ACTION_LABEL,
  COMPLAINT_CLOSE_TYPE_LABEL,
  COMPLAINT_MEASURE_LABEL,
  COMPLAINT_OPERATOR_TYPE_LABEL,
  COMPLAINT_RESPONSIBILITY_LABEL,
  COMPLAINT_SOURCE_LABEL,
  COMPLAINT_STATUS_LABEL,
  COMPLAINT_STATUS_TAG_TYPE,
  COMPLAINT_TYPE_LABEL,
  ERROR_CODES,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const error = ref('')
const data = ref(null)

const orderLoading = ref(false)
const orderError = ref('')
const order = ref(null)
const orderDrawerVisible = ref(false)
const orderNoRelation = ref(false)

const detail = computed(() => data.value?.detail || null)
const images = computed(() => detail.value?.images || [])
const processes = computed(() => detail.value?.processes || [])

const responsibilityOptions = toSelectOptions(COMPLAINT_RESPONSIBILITY_LABEL)
const measureOptions = toSelectOptions(COMPLAINT_MEASURE_LABEL)

async function load() {
  const id = route.params.id
  if (!id) return
  loading.value = true
  error.value = ''
  try {
    data.value = await fetchComplaintDetail(id, { silentError: true })
  } catch (err) {
    data.value = null
    error.value = err?.message || '投诉详情加载失败'
  } finally {
    loading.value = false
  }
}

async function loadOrder() {
  if (!detail.value?.orderId) return
  orderLoading.value = true
  orderError.value = ''
  orderNoRelation.value = false
  try {
    order.value = await fetchComplaintOrder(route.params.id, { silentError: true })
    orderDrawerVisible.value = true
  } catch (err) {
    if (err?.code === ERROR_CODES.ORDER_NOT_FOUND) {
      orderNoRelation.value = true
    } else {
      orderError.value = err?.message || '关联订单加载失败'
    }
  } finally {
    orderLoading.value = false
  }
}

watch(
  () => route.params.id,
  (id) => {
    if (id) load()
  },
  { immediate: true },
)

function goBack() {
  router.push('/complaints')
}

function goMerchant() {
  if (!detail.value?.merchantId) return
  router.push(`/merchants/${encodeURIComponent(detail.value.merchantId)}`)
}

function timelineType(action) {
  if (action === 'ACCEPT' || action === 'HANDLE' || action === 'APPEAL_REVIEW') return 'primary'
  if (action === 'MERCHANT_APPEAL') return 'warning'
  if (action === 'AUTO_CLOSE' || action === 'USER_WITHDRAW') return 'info'
  if (action === 'USER_CONFIRM') return 'success'
  return 'primary'
}

// ===================== 受理 =====================
const accepting = ref(false)
const canAccept = computed(() => detail.value?.status === 'WAIT_ACCEPT')

async function handleAccept() {
  const complainNo = detail.value?.complaintNo
  try {
    await ElMessageBox.confirm(
      `受理后投诉进入「处理中」，需在处理时限前提交处理结果。\n确定受理投诉 ${complainNo} 吗？`,
      '受理投诉',
      { type: 'info', confirmButtonText: '确认受理', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  accepting.value = true
  try {
    await acceptComplaint(route.params.id, { silentError: true })
    ElMessage.success('投诉已受理')
    await load()
  } catch (err) {
    if (err?.code === ERROR_CODES.COMPLAINT_STATUS_ILLEGAL) {
      ElMessage.error('投诉状态已变化，请刷新后查看')
      await load()
      return
    }
    ElMessage.error(err?.message || '受理失败，请稍后重试')
  } finally {
    accepting.value = false
  }
}

// ===================== 提交处理结果 =====================
const handleDialog = ref(false)
const handleSubmitting = ref(false)
const handleError = ref('')
const handleFormRef = ref(null)
const handleForm = reactive({
  responsibility: '',
  measure: '',
  handleOpinion: '',
})

const handleRules = {
  responsibility: [{ required: true, message: '请选择责任认定', trigger: 'change' }],
  measure: [{ required: true, message: '请选择处理措施', trigger: 'change' }],
  handleOpinion: [
    { required: true, message: '请填写处理说明', trigger: 'blur' },
    { max: 1000, message: '处理说明最长 1000 字', trigger: 'blur' },
  ],
}

const canHandle = computed(() => detail.value?.status === 'PROCESSING')

const measureWarning = computed(() => {
  switch (handleForm.measure) {
    case 'DISABLE':
      return '选择「停用」后，后端会立即停用该商家，并向商家发送站内通知。'
    case 'RECTIFY':
      return '选择「整改」后，后端会自动为该商家生成整改任务。'
    case 'WARNING':
      return '「警告」仅记录处理措施，当前后端未实现“累计三次触发整改”的规则。'
    default:
      return ''
  }
})

function openHandle() {
  handleForm.responsibility = ''
  handleForm.measure = ''
  handleForm.handleOpinion = ''
  handleError.value = ''
  handleDialog.value = true
}

async function submitHandle() {
  if (handleSubmitting.value) return
  handleError.value = ''
  const valid = await handleFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  const linkage = handleForm.measure === 'DISABLE'
    ? '\n\n注意：本次处理会停用该商家，并通知商家。'
    : handleForm.measure === 'RECTIFY'
      ? '\n\n注意：本次处理会为该商家生成整改任务，并通知商家。'
      : ''

  try {
    await ElMessageBox.confirm(
      `提交后投诉进入「待用户确认」，处理说明对用户可见。${linkage}\n确定提交处理结果吗？`,
      '提交处理结果',
      { type: handleForm.measure === 'DISABLE' ? 'warning' : 'info', confirmButtonText: '确认提交', cancelButtonText: '再检查一下' },
    )
  } catch {
    return
  }

  handleSubmitting.value = true
  try {
    await handleComplaint(
      route.params.id,
      {
        responsibility: handleForm.responsibility,
        measure: handleForm.measure,
        handleOpinion: handleForm.handleOpinion.trim(),
      },
      { silentError: true },
    )
    ElMessage.success('处理结果已提交')
    handleDialog.value = false
    await load()
  } catch (err) {
    if (err?.code === ERROR_CODES.COMPLAINT_STATUS_ILLEGAL) {
      handleError.value = '投诉状态已变化，请关闭弹窗并刷新详情'
    } else {
      handleError.value = err?.message || '提交失败，请稍后重试'
    }
  } finally {
    handleSubmitting.value = false
  }
}

// ===================== 申诉复核 =====================
const appealDialog = ref(false)
const appealSubmitting = ref(false)
const appealError = ref('')
const appealOpinion = ref('')

const canAppealReview = computed(
  () => detail.value?.status === 'PROCESSING' && Number(detail.value?.appealCount) > 0,
)

function openAppealReview() {
  appealOpinion.value = ''
  appealError.value = ''
  appealDialog.value = true
}

async function submitAppealReview() {
  if (appealSubmitting.value) return
  appealError.value = ''
  appealSubmitting.value = true
  try {
    await reviewComplaintAppeal(
      route.params.id,
      { opinion: appealOpinion.value.trim() || undefined },
      { silentError: true },
    )
    ElMessage.success('申诉复核完成，投诉已关闭')
    appealDialog.value = false
    await load()
  } catch (err) {
    if (err?.code === ERROR_CODES.COMPLAINT_STATUS_ILLEGAL) {
      appealError.value = '投诉状态已变化，请关闭弹窗并刷新详情'
    } else {
      appealError.value = err?.message || '复核失败，请稍后重试'
    }
  } finally {
    appealSubmitting.value = false
  }
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="detail?.complaintNo ? `投诉详情 · ${detail.complaintNo}` : '投诉详情'">
      <template #subtitle>
        <span v-if="detail">
          商家：{{ data.shopName || `商家 #${displayText(detail.merchantId)}` }} ·
          用户：{{ data.userNickname || `用户 #${displayText(data.accountId)}` }}
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回列表</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <div v-if="detail" class="admin-card">
        <div class="admin-table-toolbar">
          <div class="complaint-head">
            <StatusTag
              :value="detail.status"
              :map="COMPLAINT_STATUS_LABEL"
              :type-map="COMPLAINT_STATUS_TAG_TYPE"
            />
            <span v-if="detail.upgraded" class="admin-text-muted">已升级</span>
            <span v-if="detail.acceptDeadline" class="admin-text-muted">
              受理时限：{{ formatDateTime(detail.acceptDeadline) }}
            </span>
            <span v-if="detail.handleDeadline" class="admin-text-muted">
              处理时限：{{ formatDateTime(detail.handleDeadline) }}
            </span>
          </div>
          <div class="complaint-head__actions">
            <el-button
              v-if="canAccept"
              type="primary"
              :loading="accepting"
              @click="handleAccept"
            >
              受理投诉
            </el-button>
            <el-button
              v-if="canHandle"
              type="primary"
              @click="openHandle"
            >
              提交处理结果
            </el-button>
            <el-button
              v-if="canAppealReview"
              type="warning"
              @click="openAppealReview"
            >
              申诉复核
            </el-button>
            <el-button
              v-if="detail.orderId"
              :icon="View"
              :loading="orderLoading"
              @click="loadOrder"
            >
              查看关联订单
            </el-button>
          </div>
        </div>

        <el-alert
          v-if="orderNoRelation"
          type="info"
          :closable="false"
          show-icon
          title="该投诉没有可查看的关联订单"
          style="margin-bottom: 12px"
        />
        <el-alert
          v-if="orderError"
          type="error"
          :closable="false"
          show-icon
          :title="orderError"
          style="margin-bottom: 12px"
        />

        <el-descriptions :column="3" border>
          <el-descriptions-item label="投诉编号">{{ displayText(detail.complaintNo) }}</el-descriptions-item>
          <el-descriptions-item label="投诉类型">
            {{ COMPLAINT_TYPE_LABEL[detail.type] || displayText(detail.type) }}
          </el-descriptions-item>
          <el-descriptions-item label="来源">
            {{ COMPLAINT_SOURCE_LABEL[detail.source] || displayText(detail.source) }}
          </el-descriptions-item>
          <el-descriptions-item label="商家">
            <el-link v-if="detail.merchantId" type="primary" :underline="false" @click="goMerchant">
              {{ data.shopName || `商家 #${detail.merchantId}` }}
            </el-link>
            <span v-else class="admin-text-muted">—</span>
          </el-descriptions-item>
          <el-descriptions-item label="用户">
            {{ data.userNickname || `用户 #${displayText(data.accountId)}` }}
          </el-descriptions-item>
          <el-descriptions-item label="关联订单">
            <span v-if="detail.orderId" class="admin-mono">{{ detail.orderId }}</span>
            <span v-else class="admin-text-muted">无</span>
          </el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ displayText(detail.contactPhone) }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="用户确认时间">{{ formatDateTime(detail.userConfirmTime) }}</el-descriptions-item>
          <el-descriptions-item label="受理时限">{{ formatDateTime(detail.acceptDeadline) }}</el-descriptions-item>
          <el-descriptions-item label="处理时限">{{ formatDateTime(detail.handleDeadline) }}</el-descriptions-item>
          <el-descriptions-item label="受理时间">{{ formatDateTime(detail.acceptTime) }}</el-descriptions-item>
          <el-descriptions-item label="处理时间">{{ formatDateTime(detail.handleTime) }}</el-descriptions-item>
          <el-descriptions-item label="申诉次数">{{ displayText(detail.appealCount) }}</el-descriptions-item>
          <el-descriptions-item label="申诉截止">{{ formatDateTime(detail.appealDeadline) }}</el-descriptions-item>
          <el-descriptions-item label="重开次数">{{ displayText(detail.reopenCount) }}</el-descriptions-item>
          <el-descriptions-item label="关闭时间">{{ formatDateTime(detail.closeTime) }}</el-descriptions-item>
          <el-descriptions-item label="关闭方式">
            {{ detail.closeType ? (COMPLAINT_CLOSE_TYPE_LABEL[detail.closeType] || detail.closeType) : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="是否升级">{{ detail.upgraded ? '是' : '否' }}</el-descriptions-item>
          <el-descriptions-item label="投诉内容" :span="3">
            <span style="white-space: pre-wrap">{{ displayText(detail.content) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="责任认定">
            {{ detail.responsibility ? (COMPLAINT_RESPONSIBILITY_LABEL[detail.responsibility] || detail.responsibility) : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="处理措施">
            {{ detail.measure ? (COMPLAINT_MEASURE_LABEL[detail.measure] || detail.measure) : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="处理说明" :span="3">
            <span style="white-space: pre-wrap">{{ displayText(detail.handleOpinion) }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <template v-if="images.length">
          <div class="admin-section-title" style="margin-top: 16px">投诉图片</div>
          <div class="complaint-images">
            <PrivateImage
              v-for="fileId in images"
              :key="fileId"
              :file-id="fileId"
              :width="96"
              :height="96"
            />
          </div>
        </template>
      </div>

      <div v-if="detail" class="admin-card">
        <div class="admin-section-title">处理流水</div>
        <el-empty v-if="processes.length === 0" description="暂无处理流水" />
        <el-timeline v-else>
          <el-timeline-item
            v-for="(process, index) in processes"
            :key="index"
            :timestamp="formatDateTime(process.createTime)"
            placement="top"
            :type="timelineType(process.action)"
          >
            <div>
              <strong>{{ COMPLAINT_ACTION_LABEL[process.action] || displayText(process.action) }}</strong>
              <span class="admin-text-muted">
                · {{ COMPLAINT_OPERATOR_TYPE_LABEL[process.operatorType] || displayText(process.operatorType) }}
              </span>
            </div>
            <div
              v-if="process.fromStatus || process.toStatus"
              class="admin-text-muted"
              style="font-size: 12px; margin-top: 4px"
            >
              {{ COMPLAINT_STATUS_LABEL[process.fromStatus] || displayText(process.fromStatus) }}
              →
              {{ COMPLAINT_STATUS_LABEL[process.toStatus] || displayText(process.toStatus) }}
            </div>
            <div v-if="process.content" style="margin-top: 4px; white-space: pre-wrap">
              {{ process.content }}
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </div>

    <el-drawer
      v-model="orderDrawerVisible"
      title="关联订单"
      size="60%"
      destroy-on-close
    >
      <OrderDetailPanel v-if="order" :order="order" />
      <el-empty v-else description="暂无订单数据" />
    </el-drawer>

    <!-- 提交处理结果 -->
    <el-dialog
      v-model="handleDialog"
      title="提交处理结果"
      width="560px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="handleError"
        :title="handleError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-form
        ref="handleFormRef"
        :model="handleForm"
        :rules="handleRules"
        label-width="100px"
      >
        <el-form-item label="责任认定" prop="responsibility">
          <el-select
            v-model="handleForm.responsibility"
            placeholder="请选择责任认定"
            style="width: 100%"
            :disabled="handleSubmitting"
          >
            <el-option
              v-for="item in responsibilityOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="处理措施" prop="measure">
          <el-select
            v-model="handleForm.measure"
            placeholder="请选择处理措施"
            style="width: 100%"
            :disabled="handleSubmitting"
          >
            <el-option
              v-for="item in measureOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <div v-if="measureWarning" class="complaint-measure-warning">
            {{ measureWarning }}
          </div>
        </el-form-item>
        <el-form-item label="处理说明" prop="handleOpinion">
          <el-input
            v-model="handleForm.handleOpinion"
            type="textarea"
            :rows="5"
            maxlength="1000"
            show-word-limit
            placeholder="对用户可见；请客观描述处理结果，不要写内部沟通细节"
            :disabled="handleSubmitting"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="handleSubmitting" @click="handleDialog = false">取消</el-button>
        <el-button type="primary" :loading="handleSubmitting" @click="submitHandle">
          提交处理结果
        </el-button>
      </template>
    </el-dialog>

    <!-- 申诉复核 -->
    <el-dialog
      v-model="appealDialog"
      title="申诉复核"
      width="520px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="appealError"
        :title="appealError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <p class="complaint-appeal-tip">
        复核完成后该投诉将直接关闭（关闭方式：管理员关闭）。如不填写意见，后端会使用默认文案。
      </p>
      <el-input
        v-model="appealOpinion"
        type="textarea"
        :rows="4"
        maxlength="1000"
        show-word-limit
        placeholder="复核意见（可选）"
        :disabled="appealSubmitting"
      />
      <template #footer>
        <el-button :disabled="appealSubmitting" @click="appealDialog = false">取消</el-button>
        <el-button type="primary" :loading="appealSubmitting" @click="submitAppealReview">
          确认复核并关闭
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.complaint-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.complaint-head__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.complaint-measure-warning {
  width: 100%;
  margin-top: 6px;
  padding: 6px 10px;
  background: #fdf6ec;
  border-radius: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: #e6a23c;
}

.complaint-appeal-tip {
  margin: 0 0 12px;
  font-size: 13px;
  line-height: 1.7;
  color: #606266;
}

.complaint-images {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}
</style>
