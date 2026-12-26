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
import ReasonConfirmDialog from '@/components/ReasonConfirmDialog.vue'
import {
  disableMerchant,
  enableMerchant,
  fetchMerchantDetail,
  updateMerchantLocation,
} from '@/api/merchant'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'
import {
  APPLICATION_STATUS_LABEL,
  APPLICATION_STATUS_TAG_TYPE,
  AUDIT_RESULT_LABEL,
  AUDIT_RESULT_TAG_TYPE,
  ERROR_CODES,
  LOCATION_SOURCE_LABEL,
  MERCHANT_CHANGE_OPERATOR_LABEL,
  MERCHANT_STATUS_LABEL,
  MERCHANT_STATUS_TAG_TYPE,
  QUALIFICATION_STATUS_LABEL,
  QUALIFICATION_STATUS_TAG_TYPE,
  QUALIFICATION_TYPE_LABEL,
} from '@/constants/enums'
import { displayText, formatDate, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const dict = useDictStore()

const loading = ref(false)
const error = ref('')
const detail = ref(null)

const profile = computed(() => detail.value?.profile || null)
const qualifications = computed(() => detail.value?.qualifications || [])
const applications = computed(() => detail.value?.applications || [])
const changeLogs = computed(() => detail.value?.changeLogs || [])
const locationLogs = computed(() => detail.value?.locationLogs || [])

const activeTab = ref('profile')

async function load() {
  const id = route.params.id
  if (!id) return
  loading.value = true
  error.value = ''
  try {
    detail.value = await fetchMerchantDetail(id, { silentError: true })
  } catch (err) {
    detail.value = null
    error.value = err?.message || '商家详情加载失败'
  } finally {
    loading.value = false
  }
}

watch(
  () => route.params.id,
  (id) => {
    if (id) load()
  },
  { immediate: true },
)

onMounted(() => {
  // 详情页展示品类/区域中文名，需要确保字典已加载
  dict.ensure('MERCHANT_CATEGORY').catch(() => {})
  dict.ensure('BUSINESS_AREA').catch(() => {})
})

function goBack() {
  router.push('/merchants')
}

function formatCoord(value) {
  if (value === null || value === undefined || value === '') return '—'
  return String(value)
}

function formatVoice(value) {
  if (value === 1) return '开启'
  if (value === 0) return '静音'
  return '—'
}

function formatQuiet(start, end) {
  if (!start && !end) return '未设置'
  return `${start || '—'} ~ ${end || '—'}`
}

function canViewComplaints() {
  return auth.hasModule('COMPLAINT')
}

function goComplaints() {
  if (!profile.value || !canViewComplaints()) return
  router.push({ path: '/complaints', query: { merchantId: profile.value.id } })
}

// ===================== 停用 / 恢复 =====================
const DISABLE_ENABLED_STATUSES = ['OPEN', 'RESTING', 'PAUSED']
const disableDialog = ref(false)
const disableSubmitting = ref(false)
const enableConfirming = ref(false)

const canDisable = computed(
  () => Boolean(profile.value) && DISABLE_ENABLED_STATUSES.includes(profile.value.status),
)
const canEnable = computed(() => profile.value?.status === 'DISABLED')

function openDisable() {
  disableDialog.value = true
}

async function submitDisable(reason) {
  disableSubmitting.value = true
  try {
    await disableMerchant(profile.value.id, reason, { silentError: true })
    ElMessage.success('商家已停用，已通知商家')
    disableDialog.value = false
    await load()
  } catch (err) {
    if (err?.code === ERROR_CODES.MERCHANT_STATUS_ILLEGAL || err?.code === ERROR_CODES.MERCHANT_STATUS_CHANGED) {
      ElMessage.error('商家状态已变化，请刷新后重试')
      disableDialog.value = false
      await load()
      return
    }
    throw err
  } finally {
    disableSubmitting.value = false
  }
}

async function handleEnable() {
  const name = profile.value?.shopName || profile.value?.id
  try {
    await ElMessageBox.confirm(
      `恢复后「${name}」状态将变为「休息中」，需商家自行重新开始营业。\n确定恢复该商家吗？`,
      '恢复商家',
      { type: 'info', confirmButtonText: '确认恢复', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  enableConfirming.value = true
  try {
    await enableMerchant(profile.value.id, { silentError: true })
    ElMessage.success('商家已恢复')
    await load()
  } catch (err) {
    if (err?.code === ERROR_CODES.MERCHANT_STATUS_ILLEGAL || err?.code === ERROR_CODES.MERCHANT_STATUS_CHANGED) {
      ElMessage.error('商家状态已变化，请刷新后重试')
      await load()
      return
    }
    ElMessage.error(err?.message || '恢复失败，请稍后重试')
  } finally {
    enableConfirming.value = false
  }
}

// ===================== 修正位置 =====================
const locationDialog = ref(false)
const locationSubmitting = ref(false)
const locationError = ref('')
const locationFormRef = ref(null)
const locationForm = reactive({
  lng: undefined,
  lat: undefined,
  address: '',
  stallMark: '',
  reason: '',
})

const locationRules = {
  lng: [
    { required: true, message: '请输入经度', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        const num = Number(value)
        if (!Number.isFinite(num) || num < -180 || num > 180) {
          callback(new Error('经度范围为 -180 ~ 180'))
          return
        }
        callback()
      },
      trigger: 'blur',
    },
  ],
  lat: [
    { required: true, message: '请输入纬度', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        const num = Number(value)
        if (!Number.isFinite(num) || num < -90 || num > 90) {
          callback(new Error('纬度范围为 -90 ~ 90'))
          return
        }
        callback()
      },
      trigger: 'blur',
    },
  ],
  address: [{ max: 255, message: '地址最长 255 字', trigger: 'blur' }],
  stallMark: [{ max: 100, message: '摊位标识最长 100 字', trigger: 'blur' }],
  reason: [
    { required: true, message: '必须填写修正原因', trigger: 'blur' },
    { max: 255, message: '原因最长 255 字', trigger: 'blur' },
  ],
}

function openLocation() {
  const current = profile.value
  locationForm.lng = current?.locationLng !== null && current?.locationLng !== undefined ? Number(current.locationLng) : undefined
  locationForm.lat = current?.locationLat !== null && current?.locationLat !== undefined ? Number(current.locationLat) : undefined
  locationForm.address = current?.locationAddress || ''
  locationForm.stallMark = current?.stallMark || ''
  locationForm.reason = ''
  locationError.value = ''
  locationDialog.value = true
}

async function submitLocation() {
  if (locationSubmitting.value) return
  locationError.value = ''
  const valid = await locationFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  locationSubmitting.value = true
  try {
    await updateMerchantLocation(
      profile.value.id,
      {
        lng: locationForm.lng,
        lat: locationForm.lat,
        address: locationForm.address.trim() || undefined,
        stallMark: locationForm.stallMark.trim() || undefined,
        reason: locationForm.reason.trim(),
      },
      { silentError: true },
    )
    ElMessage.success('商家位置已修正')
    locationDialog.value = false
    await load()
  } catch (err) {
    locationError.value = err?.message || '修正失败，请稍后重试'
    if (err?.code === ERROR_CODES.MERCHANT_STATUS_CHANGED) {
      await load()
    }
  } finally {
    locationSubmitting.value = false
  }
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="profile ? `商家详情 · ${profile.shopName || profile.id}` : '商家详情'">
      <template #subtitle>
        <span v-if="profile">
          商家 ID：<span class="admin-mono">{{ displayText(profile.id) }}</span>
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回列表</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      <el-button type="primary" plain @click="openLocation">修正位置</el-button>
      <el-button
        v-if="canDisable"
        type="danger"
        plain
        @click="openDisable"
      >
        停用商家
      </el-button>
      <el-button
        v-if="canEnable"
        type="success"
        plain
        :loading="enableConfirming"
        @click="handleEnable"
      >
        恢复商家
      </el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <el-tabs v-model="activeTab" class="admin-card">
        <el-tab-pane label="基本信息" name="profile">
          <el-descriptions v-if="profile" :column="3" border>
            <el-descriptions-item label="摊位名称">{{ displayText(profile.shopName) }}</el-descriptions-item>
            <el-descriptions-item label="商家状态">
              <StatusTag
                :value="profile.status"
                :map="MERCHANT_STATUS_LABEL"
                :type-map="MERCHANT_STATUS_TAG_TYPE"
              />
            </el-descriptions-item>
            <el-descriptions-item label="状态原因">{{ displayText(profile.statusReason) }}</el-descriptions-item>
            <el-descriptions-item label="经营者">{{ displayText(profile.operatorName) }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ displayText(profile.contactPhone) }}</el-descriptions-item>
            <el-descriptions-item label="主营品类">
              {{ profile.categoryCode ? dict.labelOf('MERCHANT_CATEGORY', profile.categoryCode) : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="经营区域">
              {{ profile.areaCode ? dict.labelOf('BUSINESS_AREA', profile.areaCode) : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="摊位标识">{{ displayText(profile.stallMark) }}</el-descriptions-item>
            <el-descriptions-item label="地址">{{ displayText(profile.locationAddress) }}</el-descriptions-item>
            <el-descriptions-item label="经度">{{ formatCoord(profile.locationLng) }}</el-descriptions-item>
            <el-descriptions-item label="纬度">{{ formatCoord(profile.locationLat) }}</el-descriptions-item>
            <el-descriptions-item label="位置更新时间">{{ formatDateTime(profile.locationUpdateTime) }}</el-descriptions-item>
            <el-descriptions-item label="审核通过时间">{{ formatDateTime(profile.auditPassTime) }}</el-descriptions-item>
            <el-descriptions-item label="最近开始营业时间">{{ formatDateTime(profile.openBusinessTime) }}</el-descriptions-item>
            <el-descriptions-item label="同时制作数">{{ displayText(profile.parallelCount) }}</el-descriptions-item>
            <el-descriptions-item label="缓冲时间（分钟）">{{ displayText(profile.bufferMinutes) }}</el-descriptions-item>
            <el-descriptions-item label="语音设置">{{ formatVoice(profile.voiceEnabled) }}</el-descriptions-item>
            <el-descriptions-item label="静音时段">
              {{ formatQuiet(profile.quietStart, profile.quietEnd) }}
            </el-descriptions-item>
            <el-descriptions-item label="商家简介" :span="3">
              {{ displayText(profile.intro) }}
            </el-descriptions-item>
          </el-descriptions>
        </el-tab-pane>

        <el-tab-pane :label="`资质材料（${qualifications.length}）`" name="qualifications">
          <EmptyState v-if="qualifications.length === 0" description="暂无资质材料" />
          <el-table v-else :data="qualifications" border>
            <el-table-column label="资质类型" width="160">
              <template #default="{ row }">
                {{ QUALIFICATION_TYPE_LABEL[row.qualType] || row.qualType || '—' }}
              </template>
            </el-table-column>
            <el-table-column label="证件号" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.certNo) }}</template>
            </el-table-column>
            <el-table-column label="有效期至" width="120">
              <template #default="{ row }">{{ formatDate(row.expireDate) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <StatusTag
                  v-if="row.status"
                  :value="row.status"
                  :map="QUALIFICATION_STATUS_LABEL"
                  :type-map="QUALIFICATION_STATUS_TAG_TYPE"
                />
                <span v-else class="admin-text-muted">—</span>
              </template>
            </el-table-column>
            <el-table-column label="资质图片" width="140" align="center">
              <template #default="{ row }">
                <PrivateImage v-if="row.fileId" :file-id="row.fileId" :width="72" :height="72" />
                <span v-else class="admin-text-muted">—</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="`审核历史（${applications.length}）`" name="applications">
          <EmptyState v-if="applications.length === 0" description="暂无审核记录" />
          <div v-else class="admin-stack">
            <el-card
              v-for="app in applications"
              :key="app.applicationId"
              shadow="never"
              class="application-card"
            >
              <template #header>
                <div class="application-card__header">
                  <span>
                    第 {{ displayText(app.submitVersion) }} 版
                    <span class="admin-text-muted">· 提交于 {{ formatDateTime(app.submitTime) }}</span>
                  </span>
                  <StatusTag
                    :value="app.status"
                    :map="APPLICATION_STATUS_LABEL"
                    :type-map="APPLICATION_STATUS_TAG_TYPE"
                  />
                </div>
              </template>

              <el-descriptions :column="2" border size="small">
                <el-descriptions-item label="审核时间">{{ formatDateTime(app.auditTime) }}</el-descriptions-item>
                <el-descriptions-item label="审核人">{{ displayText(app.auditorName) }}</el-descriptions-item>
                <el-descriptions-item label="审核意见" :span="2">
                  {{ displayText(app.auditOpinion) }}
                </el-descriptions-item>
                <el-descriptions-item label="摊位名称">{{ displayText(app.shopName) }}</el-descriptions-item>
                <el-descriptions-item label="经营者">{{ displayText(app.operatorName) }}</el-descriptions-item>
                <el-descriptions-item label="身份证号">{{ displayText(app.idCard) }}</el-descriptions-item>
                <el-descriptions-item label="联系电话">{{ displayText(app.contactPhone) }}</el-descriptions-item>
                <el-descriptions-item label="地址" :span="2">{{ displayText(app.address) }}</el-descriptions-item>
                <el-descriptions-item label="品类">
                  {{ app.categoryCode ? dict.labelOf('MERCHANT_CATEGORY', app.categoryCode) : '—' }}
                </el-descriptions-item>
                <el-descriptions-item label="区域">
                  {{ app.areaCode ? dict.labelOf('BUSINESS_AREA', app.areaCode) : '—' }}
                </el-descriptions-item>
              </el-descriptions>

              <div v-if="app.snapshotAvailable === false" class="application-card__warn">
                <el-alert
                  type="warning"
                  :closable="false"
                  show-icon
                  :title="app.snapshotWarning || '该版本的快照解析失败，仅显示元数据与逐项审核结果'"
                />
              </div>

              <template v-if="app.auditResults && app.auditResults.length">
                <div class="admin-section-title" style="margin-top: 16px">逐项审核结果</div>
                <el-table :data="app.auditResults" border size="small">
                  <el-table-column prop="itemName" label="资料项" width="160" />
                  <el-table-column label="结果" width="100" align="center">
                    <template #default="{ row }">
                      <StatusTag
                        :value="row.result"
                        :map="AUDIT_RESULT_LABEL"
                        :type-map="AUDIT_RESULT_TAG_TYPE"
                      />
                    </template>
                  </el-table-column>
                  <el-table-column label="审核意见">
                    <template #default="{ row }">{{ displayText(row.opinion) }}</template>
                  </el-table-column>
                </el-table>
              </template>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane :label="`信息变更（${changeLogs.length}）`" name="changes">
          <EmptyState v-if="changeLogs.length === 0" description="暂无信息变更记录" />
          <el-table v-else :data="changeLogs" border>
            <el-table-column label="变更项" width="160">
              <template #default="{ row }">{{ row.fieldLabel || row.changeField || '—' }}</template>
            </el-table-column>
            <el-table-column label="变更前" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.oldValue) }}</template>
            </el-table-column>
            <el-table-column label="变更后" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.newValue) }}</template>
            </el-table-column>
            <el-table-column label="操作方" width="100">
              <template #default="{ row }">
                {{ MERCHANT_CHANGE_OPERATOR_LABEL[row.operatorRole] || displayText(row.operatorRole) }}
              </template>
            </el-table-column>
            <el-table-column label="变更时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.changeTime) }}</template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="`定位变更（${locationLogs.length}）`" name="locations">
          <EmptyState v-if="locationLogs.length === 0" description="暂无定位变更记录" />
          <el-table v-else :data="locationLogs" border>
            <el-table-column label="原坐标" width="180">
              <template #default="{ row }">
                {{ formatCoord(row.oldLng) }}，{{ formatCoord(row.oldLat) }}
              </template>
            </el-table-column>
            <el-table-column label="新坐标" width="180">
              <template #default="{ row }">
                {{ formatCoord(row.newLng) }}，{{ formatCoord(row.newLat) }}
              </template>
            </el-table-column>
            <el-table-column label="原地址" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.oldAddress) }}</template>
            </el-table-column>
            <el-table-column label="新地址" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.newAddress) }}</template>
            </el-table-column>
            <el-table-column label="来源" width="120">
              <template #default="{ row }">
                {{ LOCATION_SOURCE_LABEL[row.source] || displayText(row.source) }}
              </template>
            </el-table-column>
            <el-table-column label="修正原因" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ displayText(row.reason) }}</template>
            </el-table-column>
            <el-table-column label="变更时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.changeTime) }}</template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>

      <div v-if="profile" class="admin-card">
        <div class="admin-section-title">关联记录</div>
        <p class="admin-text-muted" style="margin: 0 0 12px">
          投诉与巡检记录通过各自管理端列表按商家筛选查看。
        </p>
        <el-space wrap>
          <el-button v-if="canViewComplaints()" @click="goComplaints">
            查看该商家全部投诉
          </el-button>
          <span v-else class="admin-text-muted">当前账号无投诉处理模块权限</span>
        </el-space>
      </div>
    </div>

    <ReasonConfirmDialog
      v-model="disableDialog"
      title="停用商家"
      :message="`停用后「${profile?.shopName || ''}」将不可见、不可接单，同时会向商家发送站内通知。\n此操作可通过「恢复商家」撤销。`"
      confirm-text="确认停用"
      danger
      reason-label="停用原因"
      reason-placeholder="请填写停用原因（必填，将记入审计日志）"
      :loading="disableSubmitting"
      :submit-handler="submitDisable"
    />

    <el-dialog
      v-model="locationDialog"
      title="修正商家位置"
      width="560px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="locationError"
        :title="locationError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-form
        ref="locationFormRef"
        :model="locationForm"
        :rules="locationRules"
        label-width="100px"
      >
        <el-form-item label="经度" prop="lng">
          <el-input-number
            v-model="locationForm.lng"
            :precision="6"
            :step="0.000001"
            :controls="false"
            placeholder="-180 ~ 180"
            style="width: 220px"
            :disabled="locationSubmitting"
          />
        </el-form-item>
        <el-form-item label="纬度" prop="lat">
          <el-input-number
            v-model="locationForm.lat"
            :precision="6"
            :step="0.000001"
            :controls="false"
            placeholder="-90 ~ 90"
            style="width: 220px"
            :disabled="locationSubmitting"
          />
        </el-form-item>
        <el-form-item label="地址" prop="address">
          <el-input
            v-model="locationForm.address"
            maxlength="255"
            show-word-limit
            placeholder="商家经营地址"
            :disabled="locationSubmitting"
          />
        </el-form-item>
        <el-form-item label="摊位标识" prop="stallMark">
          <el-input
            v-model="locationForm.stallMark"
            maxlength="100"
            show-word-limit
            placeholder="例如：红色遮阳棚，近地铁口"
            :disabled="locationSubmitting"
          />
        </el-form-item>
        <el-form-item label="修正原因" prop="reason">
          <el-input
            v-model="locationForm.reason"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="必填，例如：处理虚假定位举报"
            :disabled="locationSubmitting"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="locationSubmitting" @click="locationDialog = false">取消</el-button>
        <el-button type="primary" :loading="locationSubmitting" @click="submitLocation">
          确认修正
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.application-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.application-card__warn {
  margin-top: 12px;
}
</style>
