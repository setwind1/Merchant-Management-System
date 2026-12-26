<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, Plus, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import StatusTag from '@/components/StatusTag.vue'
import MerchantSelect from '@/components/MerchantSelect.vue'
import { useAuthStore } from '@/stores/auth'
import {
  fetchInspectionPlans,
  fetchInspectionTemplates,
  generateInspectionPlans,
} from '@/api/inspection'
import {
  INSPECTION_PLAN_NOTIFIED_LABEL,
  INSPECTION_PLAN_STATUS_LABEL,
  INSPECTION_PLAN_STATUS_TAG_TYPE,
} from '@/constants/enums'
import { todayDateString } from '@/utils/date'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()
const auth = useAuthStore()

const selectedDate = ref(todayDateString())
const loading = ref(false)
const error = ref('')
const plans = ref([])

// 模板名称映射：模板列表属于本模块接口，不需要商家档案权限
const templateList = ref([])
const templateNameMap = ref({})

const canPickMerchants = computed(() => auth.hasModule('MERCHANT_PROFILE'))

const statusCounts = computed(() => {
  const counts = { WAIT_EXEC: 0, RECTIFYING: 0, CLOSED: 0, total: plans.value.length }
  plans.value.forEach((plan) => {
    if (Object.prototype.hasOwnProperty.call(counts, plan.status)) counts[plan.status] += 1
  })
  return counts
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchInspectionPlans(
      { date: selectedDate.value || undefined },
      { silentError: true },
    )
    plans.value = Array.isArray(data) ? data : []
  } catch (err) {
    plans.value = []
    error.value = err?.message || '巡检计划加载失败'
  } finally {
    loading.value = false
  }
}

async function loadTemplates() {
  try {
    const data = await fetchInspectionTemplates({ silentError: true })
    const list = Array.isArray(data) ? data : []
    templateList.value = list
    const map = {}
    list.forEach((item) => {
      map[String(item.id)] = item.name || String(item.id)
    })
    templateNameMap.value = map
  } catch {
    templateList.value = []
    templateNameMap.value = {}
  }
}

onMounted(() => {
  load()
  loadTemplates()
})

watch(selectedDate, () => {
  load()
})

function templateName(id) {
  if (!id) return '—'
  return templateNameMap.value[String(id)] || `模板 #${id}`
}

// ===================== 生成巡检计划 =====================
const generateVisible = ref(false)
const generateSubmitting = ref(false)
const generateError = ref('')
const generateFormRef = ref(null)
const generateForm = reactive({
  planDate: todayDateString(),
  merchantIds: [],
  templateId: '',
  inspectorId: '',
  weeks: 1,
})

const generateRules = {
  planDate: [{ required: true, message: '请选择首次巡检日期', trigger: 'change' }],
  merchantIds: [
    {
      validator: (rule, value, callback) => {
        if (!Array.isArray(value) || value.length === 0) {
          callback(new Error('请选择至少一个商家'))
          return
        }
        callback()
      },
      trigger: 'change',
    },
  ],
  templateId: [{ required: true, message: '请选择巡检模板（录入巡检依赖模板项）', trigger: 'change' }],
  weeks: [
    {
      validator: (rule, value, callback) => {
        const num = Number(value)
        if (!Number.isInteger(num) || num < 1 || num > 8) {
          callback(new Error('连续周数范围为 1–8'))
          return
        }
        callback()
      },
      trigger: 'change',
    },
  ],
}

function openGenerate() {
  generateForm.planDate = selectedDate.value || todayDateString()
  generateForm.merchantIds = []
  generateForm.templateId = ''
  generateForm.inspectorId = ''
  generateForm.weeks = 1
  generateError.value = ''
  generateVisible.value = true
}

async function submitGenerate() {
  if (generateSubmitting.value) return
  generateError.value = ''
  const valid = await generateFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  generateSubmitting.value = true
  try {
    const payload = {
      planDate: generateForm.planDate,
      merchantIds: generateForm.merchantIds.map(String),
      templateId: generateForm.templateId,
      weeks: Number(generateForm.weeks),
    }
    if (generateForm.inspectorId) {
      payload.inspectorId = generateForm.inspectorId
    }
    const inserted = await generateInspectionPlans(payload, { silentError: true })
    ElMessage.success(`已生成 ${displayText(inserted, '0')} 条巡检计划（同日同商家已存在的计划自动跳过）`)
    generateVisible.value = false
    selectedDate.value = generateForm.planDate
    if (selectedDate.value === generateForm.planDate) {
      await load()
    }
  } catch (err) {
    generateError.value = err?.message || '生成失败，请稍后重试'
  } finally {
    generateSubmitting.value = false
  }
}

function goRecordEntry(row) {
  router.push({
    path: '/inspection/records/new',
    query: {
      planId: String(row.id),
      merchantId: String(row.merchantId),
      templateId: String(row.templateId || ''),
    },
  })
}

function canEnterRecord(row) {
  return row.status === 'WAIT_EXEC' && Boolean(row.templateId)
}

function goRectifications() {
  router.push('/inspection/rectifications')
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="巡检计划"
      subtitle="按日期查看巡检计划；仅待执行且关联模板的计划可录入巡检"
    >
      <el-button type="primary" :icon="Plus" @click="openGenerate">生成巡检计划</el-button>
      <el-button :icon="Calendar" @click="goRectifications">整改任务</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form inline class="admin-filter-form">
        <el-form-item label="计划日期">
          <el-date-picker
            v-model="selectedDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择计划日期（清空查看全部）"
            clearable
            style="width: 220px"
          />
        </el-form-item>
      </el-form>
      <div class="plan-summary">
        <span>{{ selectedDate ? `${selectedDate} 共` : '全部日期共' }} {{ statusCounts.total }} 条</span>
        <span>待执行 <b>{{ statusCounts.WAIT_EXEC }}</b></span>
        <span>整改中 <b>{{ statusCounts.RECTIFYING }}</b></span>
        <span>已闭环 <b>{{ statusCounts.CLOSED }}</b></span>
      </div>
    </div>

    <div class="admin-card">
      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState
        v-else-if="!loading && plans.length === 0"
        :description="selectedDate ? `暂无 ${selectedDate} 的巡检计划` : '暂无巡检计划'"
      >
        <el-button type="primary" :icon="Plus" @click="openGenerate">生成巡检计划</el-button>
      </EmptyState>
      <el-table v-else v-loading="loading" :data="plans" border stripe row-key="id">
        <el-table-column label="计划 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.id) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="planDate" label="计划日期" width="110" />
        <el-table-column label="商家 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.merchantId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="巡检模板" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ templateName(row.templateId) }}</template>
        </el-table-column>
        <el-table-column label="负责人 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ row.inspectorId ? displayText(row.inspectorId) : '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="INSPECTION_PLAN_STATUS_LABEL"
              :type-map="INSPECTION_PLAN_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="通知商家" width="100" align="center">
          <template #default="{ row }">
            {{ INSPECTION_PLAN_NOTIFIED_LABEL[row.notified] ?? displayText(row.notified) }}
          </template>
        </el-table-column>
        <el-table-column label="生成时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="canEnterRecord(row)"
              type="primary"
              link
              @click="goRecordEntry(row)"
            >
              录入巡检
            </el-button>
            <span v-else class="admin-text-muted">
              {{ row.status !== 'WAIT_EXEC' ? '非待执行' : '未关联模板' }}
            </span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 生成巡检计划 -->
    <el-dialog
      v-model="generateVisible"
      title="生成巡检计划"
      width="560px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="generateError"
        :title="generateError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-alert
        v-if="!canPickMerchants"
        type="warning"
        :closable="false"
        show-icon
        title="当前账号没有「商家档案」模块权限，无法调用商家列表接口选择商家。请先联系超级管理员补充权限。"
        style="margin-bottom: 12px"
      />
      <el-form
        ref="generateFormRef"
        :model="generateForm"
        :rules="generateRules"
        label-width="110px"
      >
        <el-form-item label="首次巡检日期" prop="planDate">
          <el-date-picker
            v-model="generateForm.planDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择首次巡检日期"
            :disabled="generateSubmitting"
            style="width: 220px"
          />
        </el-form-item>
        <el-form-item label="巡检商家" prop="merchantIds">
          <MerchantSelect
            v-model="generateForm.merchantIds"
            :disabled="generateSubmitting || !canPickMerchants"
          />
        </el-form-item>
        <el-form-item label="巡检模板" prop="templateId">
          <el-select
            v-model="generateForm.templateId"
            placeholder="选择巡检模板"
            style="width: 100%"
            :disabled="generateSubmitting"
          >
            <el-option
              v-for="item in templateList"
              :key="item.id"
              :label="item.name || `模板 #${item.id}`"
              :value="String(item.id)"
            />
          </el-select>
          <div class="plan-form-tip">
            录入巡检时按模板带出巡检项，因此这里必须选择模板。
          </div>
        </el-form-item>
        <el-form-item label="负责人 ID" prop="inspectorId">
          <el-input
            v-model="generateForm.inspectorId"
            placeholder="选填，管理员 ID；留空则由实际录入人担任巡检人"
            clearable
            :disabled="generateSubmitting"
          />
        </el-form-item>
        <el-form-item label="连续周数" prop="weeks">
          <el-input-number
            v-model="generateForm.weeks"
            :min="1"
            :max="8"
            :step="1"
            step-strictly
            :disabled="generateSubmitting"
          />
          <span class="plan-form-tip plan-form-tip--inline">
            按周重复生成（1–8 周）；同日同商家重复的计划会自动跳过
          </span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="generateSubmitting" @click="generateVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="generateSubmitting"
          :disabled="!canPickMerchants"
          @click="submitGenerate"
        >
          生成计划
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.plan-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  padding-bottom: 12px;
  font-size: 13px;
  color: #606266;
}

.plan-summary b {
  color: #303133;
}

.plan-form-tip {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: #909399;
}

.plan-form-tip--inline {
  width: auto;
  margin: 0 0 0 12px;
}
</style>
