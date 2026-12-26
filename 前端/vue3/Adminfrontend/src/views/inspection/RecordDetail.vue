<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'
import StatusTag from '@/components/StatusTag.vue'
import PrivateImage from '@/components/PrivateImage.vue'
import { fetchInspectionRecordDetail } from '@/api/inspection'
import {
  INSPECTION_ITEM_RESULT_LABEL,
  INSPECTION_ITEM_RESULT_TAG_TYPE,
  INSPECTION_RECORD_RESULT_LABEL,
  INSPECTION_RECORD_RESULT_TAG_TYPE,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const error = ref('')
const record = ref(null)

const items = computed(() => record.value?.items || [])
const recordId = computed(() => String(route.params.id || ''))

async function load() {
  if (!recordId.value) return
  loading.value = true
  error.value = ''
  try {
    record.value = await fetchInspectionRecordDetail(recordId.value, { silentError: true })
  } catch (err) {
    record.value = null
    error.value = err?.message || '巡检记录加载失败'
  } finally {
    loading.value = false
  }
}

watch(recordId, (id) => {
  if (id) load()
}, { immediate: true })

function goBack() {
  router.push('/inspection/records')
}
</script>

<template>
  <div class="admin-page">
    <PageHeader :title="record ? `巡检记录 · ${record.shopName || ''}` : '巡检记录详情'">
      <template #subtitle>
        <span v-if="record">
          记录 ID：<span class="admin-mono">{{ displayText(record.id) }}</span>
        </span>
      </template>
      <el-button :icon="ArrowLeft" @click="goBack">返回巡检记录</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <ErrorState v-if="error" :message="error" @retry="load" />

    <div v-else v-loading="loading" class="admin-stack">
      <div v-if="record" class="admin-card">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="商家">
            {{ record.shopName || `商家 #${displayText(record.merchantId)}` }}
          </el-descriptions-item>
          <el-descriptions-item label="计划 ID">
            <span class="admin-mono">{{ displayText(record.planId) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="巡检人">
            {{ record.inspectorName || (record.inspectorId ? `管理员 #${record.inspectorId}` : '—') }}
          </el-descriptions-item>
          <el-descriptions-item label="巡检时间">{{ formatDateTime(record.inspectTime) }}</el-descriptions-item>
          <el-descriptions-item label="总体结论">
            <StatusTag
              :value="record.result"
              :map="INSPECTION_RECORD_RESULT_LABEL"
              :type-map="INSPECTION_RECORD_RESULT_TAG_TYPE"
            />
          </el-descriptions-item>
          <el-descriptions-item label="评分">{{ displayText(record.score) }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="3">
            <span style="white-space: pre-wrap">{{ displayText(record.remark) }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div v-if="record" class="admin-card">
        <div class="admin-section-title">逐项结论</div>
        <EmptyState v-if="items.length === 0" description="无逐项结论" />
        <el-table v-else :data="items" border>
          <el-table-column prop="itemName" label="巡检项" min-width="160" show-overflow-tooltip />
          <el-table-column label="结论" width="100" align="center">
            <template #default="{ row }">
              <StatusTag
                :value="row.result"
                :map="INSPECTION_ITEM_RESULT_LABEL"
                :type-map="INSPECTION_ITEM_RESULT_TAG_TYPE"
              />
            </template>
          </el-table-column>
          <el-table-column label="问题描述" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ displayText(row.problemDesc) }}</template>
          </el-table-column>
          <el-table-column label="现场照片" min-width="220">
            <template #default="{ row }">
              <div v-if="row.photoIds && row.photoIds.length" class="record-photos">
                <PrivateImage
                  v-for="fileId in row.photoIds"
                  :key="fileId"
                  :file-id="fileId"
                  :width="64"
                  :height="64"
                />
              </div>
              <span v-else class="admin-text-muted">—</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<style scoped>
.record-photos {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
</style>
