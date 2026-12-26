<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import FileUploader from '@/components/FileUploader.vue'
import { fetchInspectionPlans, fetchInspectionTemplateItems, submitInspectionRecord } from '@/api/inspection'
import {
  ERROR_CODES,
  INSPECTION_ITEM_RESULT_LABEL,
  INSPECTION_PLAN_STATUS_LABEL,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)

const plan = ref(null)
const items = reactive([])

const planId = computed(() => String(route.query.planId || ''))
const merchantId = computed(() => String(route.query.merchantId || ''))

const resultOptions = Object.entries(INSPECTION_ITEM_RESULT_LABEL).map(([value, label]) => ({
  value,
  label,
}))

const failCount = computed(() => items.filter((item) => item.result === 'FAIL').length)
const passCount = computed(() => items.filter((item) => item.result === 'PASS').length)
const allDecided = computed(() => items.length > 0 && items.every((item) => item.result))
const hasFailWithoutDesc = computed(() =>
  items.some((item) => item.result === 'FAIL' && !item.problemDesc.trim()),
)

async function load() {
  if (!planId.value) {
    loadError.value = '缺少计划参数，请从巡检计划列表进入'
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const data = await fetchInspectionPlans({}, { silentError: true })
    const list = Array.isArray(data) ? data : []
    plan.value = list.find((item) => String(item.id) === planId.value) || null
    if (!plan.value) {
      loadError.value = '未找到对应的巡检计划，可能已被删除'
      return
    }
    if (plan.value.status !== 'WAIT_EXEC') {
      loadError.value = `该计划当前状态为「${INSPECTION_PLAN_STATUS_LABEL[plan.value.status] || plan.value.status}」，仅待执行计划可录入巡检`
      return
    }
    if (!plan.value.templateId) {
      loadError.value = '该计划未关联巡检模板，无法带出巡检项；请先生成带模板的计划'
      return
    }
    const templateItems = await fetchInspectionTemplateItems(plan.value.templateId, {
      silentError: true,
    })
    items.splice(
      0,
      items.length,
      ...(Array.isArray(templateItems) ? templateItems : []).map((item) => ({
        templateItemId: item.id,
        itemName: item.itemName,
        standard: item.standard,
        result: '',
        problemDesc: '',
        photoIds: [],
      })),
    )
  } catch (err) {
    loadError.value = err?.message || '巡检项加载失败'
  } finally {
    loading.value = false
  }
}

watch(planId, (id) => {
  if (id) load()
}, { immediate: true })

function goBack() {
  router.push('/inspection/plans')
}

function resetResult(item) {
  if (item.result !== 'FAIL') {
    item.problemDesc = ''
  }
}

function validate() {
  if (items.length === 0) {
    ElMessage.warning('没有可提交的巡检项')
    return false
  }
  if (!allDecided.value) {
    ElMessage.warning('请为每个巡检项选择结论')
    return false
  }
  if (hasFailWithoutDesc.value) {
    ElMessage.warning('存在“不通过”项未填写问题描述')
    return false
  }
  return true
}

async function submit() {
  if (submitting.value) return
  if (!validate()) return

  const failHint = failCount.value > 0
    ? `\n本次有 ${failCount.value} 项不通过，提交后将自动为该商家生成整改任务（期限 7 天）并通知商家。`
    : ''

  try {
    await ElMessageBox.confirm(
      `提交后一条计划只对应一条巡检记录，无法重复提交。${failHint}\n确定提交吗？`,
      '提交巡检记录',
      { type: failCount.value > 0 ? 'warning' : 'info', confirmButtonText: '确认提交', cancelButtonText: '再检查一下' },
    )
  } catch {
    return
  }

  submitting.value = true
  try {
    await submitInspectionRecord(
      {
        planId: planId.value,
        merchantId: plan.value.merchantId,
        items: items.map((item, index) => ({
          templateItemId: item.templateItemId,
          itemName: item.itemName,
          result: item.result,
          problemDesc: item.result === 'FAIL' ? item.problemDesc.trim() : undefined,
          photoIds: item.photoIds.length ? item.photoIds : undefined,
          sortNo: index,
        })),
      },
      { silentError: true },
    )
    ElMessage.success(
      failCount.value > 0 ? '巡检记录已提交，已生成整改任务并通知商家' : '巡检记录已提交',
    )
    router.replace('/inspection/records')
  } catch (err) {
    if (err?.code === ERROR_CODES.INSPECTION_PLAN_NOT_EXECUTABLE) {
      ElMessage.error('该计划已不是待执行状态，请返回计划列表刷新')
    } else if (err?.code === ERROR_CODES.INSPECTION_RECORD_EXISTS) {
      ElMessage.error('该计划已存在巡检记录，不能重复提交')
    } else {
      ElMessage.error(err?.message || '提交失败，请稍后重试')
    }
  } finally {
    submitting.value = false
  }
}

void formatDateTime
void displayText
</script>

<template>
  <div class="admin-page">
    <PageHeader title="录入巡检" subtitle="按模板逐项给出结论；存在不通过项时会自动生成整改任务">
      <el-button :icon="ArrowLeft" @click="goBack">返回巡检计划</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">重新加载</el-button>
    </PageHeader>

    <ErrorState v-if="loadError" :message="loadError" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <div v-if="plan" class="admin-card">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="计划 ID">
            <span class="admin-mono">{{ displayText(plan.id) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="计划日期">{{ displayText(plan.planDate) }}</el-descriptions-item>
          <el-descriptions-item label="计划状态">
            {{ INSPECTION_PLAN_STATUS_LABEL[plan.status] || plan.status }}
          </el-descriptions-item>
          <el-descriptions-item label="商家 ID">
            <span class="admin-mono">{{ displayText(plan.merchantId) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="巡检模板 ID">
            <span class="admin-mono">{{ displayText(plan.templateId) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="负责人 ID">
            <span class="admin-mono">{{ displayText(plan.inspectorId) }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div v-if="plan" class="admin-card">
        <div class="admin-table-toolbar">
          <div class="admin-section-title" style="margin: 0">巡检项（{{ items.length }} 项）</div>
          <span class="admin-text-muted">
            通过 {{ passCount }} · 不通过 {{ failCount }}
          </span>
        </div>

        <ErrorState v-if="items.length === 0" title="模板没有巡检项" message="请先在巡检模板中补充巡检项" />
        <div v-else class="record-entry">
          <div v-for="(item, index) in items" :key="item.templateItemId || index" class="record-entry__item">
            <div class="record-entry__head">
              <span class="record-entry__name">{{ item.itemName }}</span>
              <span class="record-entry__standard">标准：{{ item.standard || '—' }}</span>
            </div>

            <el-radio-group v-model="item.result" @change="resetResult(item)">
              <el-radio v-for="option in resultOptions" :key="option.value" :value="option.value">
                {{ option.label }}
              </el-radio>
            </el-radio-group>

            <template v-if="item.result === 'FAIL'">
              <el-input
                v-model="item.problemDesc"
                type="textarea"
                :rows="2"
                placeholder="必填：描述不通过的具体问题"
                style="margin-top: 8px"
              />
            </template>

            <div v-if="item.result && item.result !== 'NA'" style="margin-top: 8px">
              <FileUploader v-model="item.photoIds" biz-type="INSPECTION" :max="6" :size="72" />
            </div>
          </div>
        </div>

        <div class="record-entry__actions">
          <el-button type="primary" :loading="submitting" :disabled="!allDecided" @click="submit">
            提交巡检记录
          </el-button>
          <span class="admin-text-muted">
            {{ allDecided ? '已为全部巡检项给出结论' : '请为每个巡检项选择结论' }}
          </span>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.record-entry__item {
  padding: 14px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  margin-bottom: 12px;
}

.record-entry__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.record-entry__name {
  font-weight: 600;
  color: #303133;
}

.record-entry__standard {
  font-size: 12px;
  color: #909399;
}

.record-entry__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 16px;
}
</style>
