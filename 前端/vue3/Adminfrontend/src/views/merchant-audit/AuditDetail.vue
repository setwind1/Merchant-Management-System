<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'
import StatusTag from '@/components/StatusTag.vue'
import PrivateImage from '@/components/PrivateImage.vue'
import {
  auditApplication,
  fetchApplicationDetail,
  fetchApplicationHistory,
} from '@/api/merchant'
import { useDictStore } from '@/stores/dict'
import {
  APPLICATION_GROUP_LABEL,
  APPLICATION_STATUS_LABEL,
  APPLICATION_STATUS_TAG_TYPE,
  AUDIT_RESULT_LABEL,
  AUDIT_RESULT_TAG_TYPE,
  ERROR_CODES,
  MERCHANT_STATUS_LABEL,
  MERCHANT_STATUS_TAG_TYPE,
  QUALIFICATION_TYPE_LABEL,
} from '@/constants/enums'
import { displayText, formatDate, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const dict = useDictStore()

const GROUP_ORDER = ['SUBJECT', 'BUSINESS', 'QUALIFICATION', 'LOCATION']

const loading = ref(false)
const error = ref('')
const detail = ref(null)
const submitting = ref(false)

const historyLoading = ref(false)
const historyError = ref('')
const history = ref([])

// itemId -> { result, opinion }
const decisions = reactive({})
const decisionErrors = reactive({})
const overallOpinion = ref('')

const applicationId = computed(() => String(route.params.applicationId || ''))
const isPending = computed(() => detail.value?.status === 'WAIT_AUDIT')

const auditItems = computed(() => {
  const items = detail.value?.auditItems || []
  return [...items].sort((a, b) => (a.sortNo ?? 0) - (b.sortNo ?? 0))
})

const groupedItems = computed(() => {
  const map = new Map()
  auditItems.value.forEach((item) => {
    const group = item.itemGroup || 'OTHER'
    if (!map.has(group)) map.set(group, [])
    map.get(group).push(item)
  })
  return [...map.entries()]
    .sort(([a], [b]) => {
      const ai = GROUP_ORDER.indexOf(a)
      const bi = GROUP_ORDER.indexOf(b)
      return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi)
    })
    .map(([group, items]) => ({
      group,
      title: APPLICATION_GROUP_LABEL[group] || group,
      items,
    }))
})

const resultMap = computed(() => {
  const map = new Map()
  ;(detail.value?.auditResults || []).forEach((item) => {
    if (item.itemId) map.set(String(item.itemId), item)
    if (item.itemCode) map.set(`code:${item.itemCode}`, item)
  })
  return map
})

const hasUnsubmittableItem = computed(() => auditItems.value.some((item) => !item.itemId))

const rejectItems = computed(() =>
  auditItems.value.filter((item) => decisions[item.itemId]?.result === 'REJECT'),
)

const allDecided = computed(() =>
  auditItems.value.length > 0 &&
  auditItems.value.every((item) => decisions[item.itemId]?.result === 'PASS' || decisions[item.itemId]?.result === 'REJECT'),
)

const willReject = computed(() => rejectItems.value.length > 0)

function resultOf(item) {
  if (item.itemId && resultMap.value.has(String(item.itemId))) {
    return resultMap.value.get(String(item.itemId))
  }
  if (item.itemCode && resultMap.value.has(`code:${item.itemCode}`)) {
    return resultMap.value.get(`code:${item.itemCode}`)
  }
  return null
}

function valueDisplay(item) {
  if (item.valueType === 'FILE') return ''
  if (item.itemCode === 'CATEGORY_CODE' && item.value) {
    return dict.labelOf('MERCHANT_CATEGORY', item.value)
  }
  if (item.itemCode === 'AREA_CODE' && item.value) {
    return dict.labelOf('BUSINESS_AREA', item.value)
  }
  return displayText(item.value, '未填写')
}

function initDecisions() {
  Object.keys(decisions).forEach((key) => delete decisions[key])
  Object.keys(decisionErrors).forEach((key) => delete decisionErrors[key])
  overallOpinion.value = ''
  auditItems.value.forEach((item) => {
    if (!item.itemId) return
    decisions[item.itemId] = {
      result: '',
      opinion: '',
    }
  })
}

async function load() {
  if (!applicationId.value) return
  loading.value = true
  error.value = ''
  try {
    detail.value = await fetchApplicationDetail(applicationId.value, { silentError: true })
    initDecisions()
  } catch (err) {
    detail.value = null
    error.value = err?.message || '申请详情加载失败'
  } finally {
    loading.value = false
  }
}

async function loadHistory() {
  const merchantId = detail.value?.merchantId
  if (!merchantId) {
    history.value = []
    return
  }
  historyLoading.value = true
  historyError.value = ''
  try {
    const data = await fetchApplicationHistory(merchantId, { silentError: true })
    history.value = Array.isArray(data) ? data : []
  } catch (err) {
    history.value = []
    historyError.value = err?.message || '历史版本加载失败'
  } finally {
    historyLoading.value = false
  }
}

watch(
  applicationId,
  (id) => {
    if (id) {
      detail.value = null
      history.value = []
      load()
    }
  },
  { immediate: true },
)

watch(
  () => detail.value?.merchantId,
  (merchantId) => {
    if (merchantId) loadHistory()
  },
)

onMounted(() => {
  dict.ensure('MERCHANT_CATEGORY').catch(() => {})
  dict.ensure('BUSINESS_AREA').catch(() => {})
})

function goBack() {
  router.push('/merchant-audit')
}

function setDecision(item, result) {
  if (!item.itemId) return
  decisions[item.itemId].result = result
  decisionErrors[item.itemId] = ''
  if (result === 'PASS') decisions[item.itemId].opinion = ''
}

function onOpinionInput(item) {
  decisionErrors[item.itemId] = ''
}

function validateForm() {
  if (!isPending.value) {
    ElMessage.warning('该申请已审核，不能重复提交')
    return false
  }
  if (auditItems.value.length === 0) {
    ElMessage.warning('缺少资料项定义，无法提交审核')
    return false
  }
  if (hasUnsubmittableItem.value) {
    ElMessage.warning('存在缺少资料项 ID 的待审核项，无法提交审核')
    return false
  }
  let ok = true
  auditItems.value.forEach((item) => {
    const decision = decisions[item.itemId]
    if (!decision?.result) {
      decisionErrors[item.itemId] = '请选择通过或不通过'
      ok = false
      return
    }
    if (decision.result === 'REJECT' && !decision.opinion.trim()) {
      decisionErrors[item.itemId] = '不通过时必须填写审核意见'
      ok = false
      return
    }
    if (decision.opinion.length > 500) {
      decisionErrors[item.itemId] = '审核意见不能超过 500 字'
      ok = false
    }
  })
  if (willReject.value && overallOpinion.value.trim()) {
    ElMessage.warning('存在不通过项时不能填写总体意见，请清空“总体意见”')
    ok = false
  }
  return ok
}

async function submitAudit() {
  if (submitting.value) return
  if (!validateForm()) return

  const items = auditItems.value.map((item) => ({
    itemId: item.itemId,
    result: decisions[item.itemId].result,
    opinion: decisions[item.itemId].opinion.trim(),
  }))
  const payload = { items }
  if (!willReject.value) {
    payload.overallOpinion = overallOpinion.value.trim() || undefined
  }

  const rejectCount = rejectItems.value.length
  const message = willReject.value
    ? `有 ${rejectCount} 个资料项不通过，提交后该申请将被驳回，系统会自动按不通过项汇总驳回意见，商家将收到审核结果通知。确定驳回吗？`
    : '全部资料项通过，提交后入驻申请审核通过，商家状态将变为「休息中」，商家将收到审核结果通知。确定通过吗？'

  try {
    await ElMessageBox.confirm(message, willReject.value ? '确认驳回' : '确认通过', {
      type: willReject.value ? 'warning' : 'info',
      confirmButtonText: willReject.value ? '确认驳回' : '确认通过',
      cancelButtonText: '再检查一下',
    })
  } catch {
    return
  }

  submitting.value = true
  try {
    detail.value = await auditApplication(applicationId.value, payload, { silentError: true })
    initDecisions()
    ElMessage.success(willReject.value ? '已驳回该入驻申请' : '已通过该入驻申请')
    await loadHistory()
  } catch (err) {
    if (err?.code === ERROR_CODES.PARAM_INVALID) {
      ElMessage.error(err.message || '提交内容不合规，请检查后重试')
    } else {
      ElMessage.error(err?.message || '审核提交失败，请刷新后重试')
    }
    // 状态冲突等错误：刷新详情让用户看到最新状态
    if (err?.code === ERROR_CODES.MERCHANT_STATUS_ILLEGAL || err?.status === 404) {
      await load()
    }
  } finally {
    submitting.value = false
  }
}

function goHistory(applicationIdValue) {
  router.push(`/merchant-audit/${encodeURIComponent(applicationIdValue)}`)
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      :title="detail ? `商家审核 · ${detail.shopName || '申请 #' + applicationId}` : '商家审核详情'"
    >
      <template #subtitle>
        <span v-if="detail">
          申请 ID：<span class="admin-mono">{{ applicationId }}</span>
          · 商家 ID：<span class="admin-mono">{{ displayText(detail.merchantId) }}</span>
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回待审核列表</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <template v-if="detail">
        <el-alert
          v-if="detail.snapshotAvailable === false"
          type="warning"
          show-icon
          :closable="false"
          :title="detail.snapshotWarning || '该申请版本的快照解析失败，无法展示本次提交的资料明细'"
        />

        <div class="admin-card">
          <div class="admin-table-toolbar">
            <div class="audit-head">
              <StatusTag
                :value="detail.status"
                :map="APPLICATION_STATUS_LABEL"
                :type-map="APPLICATION_STATUS_TAG_TYPE"
              />
              <span class="admin-text-muted">第 {{ displayText(detail.submitVersion) }} 次提交</span>
              <span v-if="detail.status !== 'WAIT_AUDIT'" class="admin-text-muted">
                该版本已审核，以下为审核记录（只读）
              </span>
            </div>
            <span v-if="detail.auditorName" class="admin-text-muted">
              审核人：{{ detail.auditorName }}
            </span>
          </div>

          <el-descriptions :column="3" border>
            <el-descriptions-item label="摊位名称">{{ displayText(detail.shopName) }}</el-descriptions-item>
            <el-descriptions-item label="经营者">{{ displayText(detail.operatorName) }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ displayText(detail.contactPhone) }}</el-descriptions-item>
            <el-descriptions-item label="身份证号">{{ displayText(detail.idCard) }}</el-descriptions-item>
            <el-descriptions-item label="主营品类">
              {{ detail.categoryCode ? dict.labelOf('MERCHANT_CATEGORY', detail.categoryCode) : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="经营区域">
              {{ detail.areaCode ? dict.labelOf('BUSINESS_AREA', detail.areaCode) : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ formatDateTime(detail.submitTime) }}</el-descriptions-item>
            <el-descriptions-item label="审核时间">{{ formatDateTime(detail.auditTime) }}</el-descriptions-item>
            <el-descriptions-item label="申请状态">
              <StatusTag
                :value="detail.status"
                :map="APPLICATION_STATUS_LABEL"
                :type-map="APPLICATION_STATUS_TAG_TYPE"
              />
            </el-descriptions-item>
            <el-descriptions-item label="商家当前状态">
              <StatusTag
                v-if="detail.merchantStatus"
                :value="detail.merchantStatus"
                :map="MERCHANT_STATUS_LABEL"
                :type-map="MERCHANT_STATUS_TAG_TYPE"
              />
              <span v-else class="admin-text-muted">—</span>
            </el-descriptions-item>
            <el-descriptions-item label="地址" :span="2">{{ displayText(detail.address) }}</el-descriptions-item>
            <el-descriptions-item label="摊位标识">{{ displayText(detail.stallMark) }}</el-descriptions-item>
            <el-descriptions-item label="经度">{{ displayText(detail.lng) }}</el-descriptions-item>
            <el-descriptions-item label="纬度">{{ displayText(detail.lat) }}</el-descriptions-item>
            <el-descriptions-item label="商家简介" :span="3">
              <span style="white-space: pre-wrap">{{ displayText(detail.intro) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="审核意见" :span="3">
              <span style="white-space: pre-wrap">{{ displayText(detail.auditOpinion) }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div v-if="detail.qualifications && detail.qualifications.length" class="admin-card">
          <div class="admin-section-title">资质材料</div>
          <el-table :data="detail.qualifications" border size="small">
            <el-table-column label="资质类型" width="160">
              <template #default="{ row }">
                {{ QUALIFICATION_TYPE_LABEL[row.qualType] || displayText(row.qualType) }}
              </template>
            </el-table-column>
            <el-table-column label="证件号" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.certNo) }}</template>
            </el-table-column>
            <el-table-column label="有效期至" width="120">
              <template #default="{ row }">{{ formatDate(row.expireDate) }}</template>
            </el-table-column>
            <el-table-column label="图片" width="120" align="center">
              <template #default="{ row }">
                <PrivateImage v-if="row.fileId" :file-id="row.fileId" :width="72" :height="72" />
                <span v-else class="admin-text-muted">—</span>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="admin-card">
          <div class="admin-table-toolbar">
            <div class="admin-section-title" style="margin: 0">逐项审核</div>
            <span v-if="isPending" class="admin-text-muted">
              共 {{ auditItems.length }} 个资料项，全部给出结论后才能提交
            </span>
            <span v-else class="admin-text-muted">历史审核结果（只读）</span>
          </div>

          <EmptyState v-if="auditItems.length === 0" description="该版本缺少资料项定义，无法展示逐项审核内容" />

          <template v-else>
            <div v-for="group in groupedItems" :key="group.group" class="audit-group">
              <div class="audit-group__title">{{ group.title }}</div>
              <div v-for="item in group.items" :key="item.itemCode || item.itemId" class="audit-item">
                <div class="audit-item__head">
                  <span class="audit-item__name">
                    {{ displayText(item.itemName) }}
                    <span v-if="item.required" class="audit-item__required">*</span>
                  </span>
                  <span class="audit-item__meta">
                    {{ item.valueType }}<template v-if="item.maxLength"> · 最多 {{ item.maxLength }} 字</template>
                  </span>
                </div>

                <div class="audit-item__value">
                  <template v-if="item.valueType === 'FILE'">
                    <div v-if="item.fileId || item.certNo || item.expireDate" class="audit-item__file">
                      <PrivateImage v-if="item.fileId" :file-id="item.fileId" :width="96" :height="96" />
                      <div class="audit-item__file-meta">
                        <div v-if="item.certNo">证件号：{{ item.certNo }}</div>
                        <div v-if="item.expireDate">有效期至：{{ formatDate(item.expireDate) }}</div>
                        <div v-if="!item.certNo && !item.expireDate" class="admin-text-muted">未填写证件号/有效期</div>
                      </div>
                    </div>
                    <span v-else class="admin-text-muted">未上传材料</span>
                  </template>
                  <span v-else>{{ valueDisplay(item) }}</span>
                </div>

                <template v-if="isPending">
                  <div class="audit-item__decision">
                    <el-radio-group
                      :model-value="decisions[item.itemId]?.result || ''"
                      :disabled="!item.itemId"
                      @update:model-value="setDecision(item, $event)"
                    >
                      <el-radio value="PASS">{{ AUDIT_RESULT_LABEL.PASS }}</el-radio>
                      <el-radio value="REJECT">{{ AUDIT_RESULT_LABEL.REJECT }}</el-radio>
                    </el-radio-group>
                    <span v-if="!item.itemId" class="admin-text-muted">缺少资料项 ID，无法评审</span>
                  </div>
                  <div v-if="decisions[item.itemId]?.result === 'REJECT'" class="audit-item__opinion">
                    <el-input
                      v-model="decisions[item.itemId].opinion"
                      type="textarea"
                      :rows="2"
                      :maxlength="item.maxLength && item.maxLength < 500 ? item.maxLength : 500"
                      show-word-limit
                      placeholder="请填写不通过原因（必填，商家可见）"
                      @input="onOpinionInput(item)"
                    />
                  </div>
                  <div v-if="decisionErrors[item.itemId]" class="audit-item__error">
                    {{ decisionErrors[item.itemId] }}
                  </div>
                </template>
                <template v-else>
                  <div v-if="resultOf(item)" class="audit-item__decision">
                    <StatusTag
                      :value="resultOf(item).result"
                      :map="AUDIT_RESULT_LABEL"
                      :type-map="AUDIT_RESULT_TAG_TYPE"
                    />
                    <span v-if="resultOf(item).opinion" class="audit-item__opinion-text">
                      {{ resultOf(item).opinion }}
                    </span>
                  </div>
                  <div v-else class="admin-text-muted">无审核结果记录</div>
                </template>
              </div>
            </div>

            <div v-if="isPending" class="audit-submit">
              <el-form label-position="top">
                <el-form-item label="总体意见（可选，全部通过时作为通过备注；存在不通过项时必须留空）">
                  <el-input
                    v-model="overallOpinion"
                    type="textarea"
                    :rows="3"
                    :maxlength="1000"
                    show-word-limit
                    :disabled="willReject"
                    :placeholder="willReject ? '存在不通过项，驳回意见由系统按不通过项自动汇总，不能填写总体意见' : '选填，例如：资料齐全，同意入驻'"
                  />
                </el-form-item>
              </el-form>

              <el-alert
                v-if="willReject"
                type="warning"
                :closable="false"
                show-icon
                :title="`当前有 ${rejectItems.length} 个资料项选择“不通过”，提交后将驳回整个申请；驳回意见会按资料项顺序自动汇总。`"
                style="margin-bottom: 12px"
              />

              <div class="audit-submit__actions">
                <el-button
                  type="danger"
                  :loading="submitting"
                  :disabled="!allDecided || hasUnsubmittableItem || auditItems.length === 0 || !willReject"
                  @click="submitAudit"
                >
                  提交审核（驳回）
                </el-button>
                <el-button
                  type="primary"
                  :loading="submitting"
                  :disabled="!allDecided || hasUnsubmittableItem || auditItems.length === 0 || willReject"
                  @click="submitAudit"
                >
                  提交审核（通过）
                </el-button>
                <span class="admin-text-muted">
                  {{ allDecided ? '已为全部资料项给出结论' : '请为每个资料项选择通过或不通过' }}
                </span>
              </div>
            </div>
          </template>
        </div>

        <div class="admin-card">
          <div class="admin-section-title">该商家历史申请版本</div>
          <ErrorState v-if="historyError" :message="historyError" @retry="loadHistory" />
          <div v-else v-loading="historyLoading">
            <EmptyState v-if="!historyLoading && history.length === 0" description="暂无历史申请版本" />
            <el-table v-else :data="history" border size="small">
              <el-table-column label="申请 ID" width="180">
                <template #default="{ row }">
                  <span class="admin-mono">{{ displayText(row.applicationId) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="版本" width="70" align="center">
                <template #default="{ row }">第 {{ row.submitVersion }} 版</template>
              </el-table-column>
              <el-table-column label="状态" width="100" align="center">
                <template #default="{ row }">
                  <StatusTag
                    :value="row.status"
                    :map="APPLICATION_STATUS_LABEL"
                    :type-map="APPLICATION_STATUS_TAG_TYPE"
                  />
                </template>
              </el-table-column>
              <el-table-column label="提交时间" width="170">
                <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
              </el-table-column>
              <el-table-column label="审核时间" width="170">
                <template #default="{ row }">{{ formatDateTime(row.auditTime) }}</template>
              </el-table-column>
              <el-table-column prop="auditorName" label="审核人" width="110" />
              <el-table-column label="审核意见" min-width="200" show-overflow-tooltip>
                <template #default="{ row }">{{ displayText(row.auditOpinion) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="100" align="center">
                <template #default="{ row }">
                  <el-button
                    v-if="String(row.applicationId) !== applicationId"
                    type="primary"
                    link
                    @click="goHistory(row.applicationId)"
                  >
                    查看
                  </el-button>
                  <span v-else class="admin-text-muted">当前</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.audit-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.audit-group {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  margin-bottom: 16px;
  overflow: hidden;
}

.audit-group__title {
  padding: 10px 14px;
  background: #f5f7fa;
  font-weight: 600;
  color: #303133;
}

.audit-item {
  padding: 12px 14px;
  border-top: 1px solid #ebeef5;
}

.audit-item__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.audit-item__name {
  font-weight: 600;
  color: #303133;
}

.audit-item__required {
  color: #f56c6c;
  margin-left: 2px;
}

.audit-item__meta {
  font-size: 12px;
  color: #909399;
}

.audit-item__value {
  margin: 8px 0;
  line-height: 1.6;
  color: #606266;
  word-break: break-word;
  white-space: pre-wrap;
}

.audit-item__file {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.audit-item__file-meta {
  font-size: 13px;
  color: #606266;
}

.audit-item__decision {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.audit-item__opinion {
  margin-top: 8px;
}

.audit-item__opinion-text {
  color: #f56c6c;
  white-space: pre-wrap;
}

.audit-item__error {
  margin-top: 4px;
  font-size: 12px;
  color: #f56c6c;
}

.audit-submit {
  margin-top: 8px;
}

.audit-submit__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
