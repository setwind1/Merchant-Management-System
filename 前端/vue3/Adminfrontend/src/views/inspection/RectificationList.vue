<script setup>
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import PrivateImage from '@/components/PrivateImage.vue'
import { usePagedList } from '@/composables/usePagedList'
import { fetchRectifications } from '@/api/inspection'
import {
  RECTIFICATION_SOURCE_LABEL,
  RECTIFICATION_STATUS_LABEL,
  RECTIFICATION_STATUS_TAG_TYPE,
  REVIEW_RESULT_LABEL,
  REVIEW_RESULT_TAG_TYPE,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()

const statusOptions = toSelectOptions(RECTIFICATION_STATUS_LABEL)

const filters = reactive({
  status: '',
})

const {
  page,
  size,
  total,
  list,
  loading,
  error,
  loaded,
  load,
  search,
  setPage,
  setSize,
} = usePagedList(fetchRectifications, {
  getParams: () => ({
    status: filters.status || undefined,
  }),
})

function handleSearch() {
  search()
}

function handleReset() {
  filters.status = ''
  search()
}

function goDetail(row) {
  router.push(`/inspection/rectifications/${encodeURIComponent(row.id)}`)
}

function hasFiles(submission) {
  return Array.isArray(submission?.fileIds) && submission.fileIds.length > 0
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="整改任务"
      subtitle="查看整改要求与商家提交材料；待复核任务可执行复核（通过闭环 / 退回重新计时）"
    />

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="整改状态">
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 160px" @change="handleSearch">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 条整改任务</span>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无整改任务" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="rect-expand">
              <div class="admin-section-title">整改要求</div>
              <p style="margin: 0 0 12px; white-space: pre-wrap">{{ displayText(row.requirement) }}</p>
              <template v-if="row.latestSubmission">
                <div class="admin-section-title">
                  最近一次提交（第 {{ row.latestSubmission.submitNo }} 次）
                </div>
                <el-descriptions :column="2" border size="small">
                  <el-descriptions-item label="提交时间">
                    {{ formatDateTime(row.latestSubmission.submitTime) }}
                  </el-descriptions-item>
                  <el-descriptions-item label="复核结果">
                    <StatusTag
                      v-if="row.latestSubmission.reviewResult"
                      :value="row.latestSubmission.reviewResult"
                      :map="REVIEW_RESULT_LABEL"
                      :type-map="REVIEW_RESULT_TAG_TYPE"
                    />
                    <span v-else class="admin-text-muted">待复核</span>
                  </el-descriptions-item>
                  <el-descriptions-item label="提交说明" :span="2">
                    <span style="white-space: pre-wrap">{{ displayText(row.latestSubmission.content) }}</span>
                  </el-descriptions-item>
                  <el-descriptions-item label="复核意见" :span="2">
                    <span style="white-space: pre-wrap">{{ displayText(row.latestSubmission.reviewOpinion) }}</span>
                  </el-descriptions-item>
                </el-descriptions>
                <template v-if="hasFiles(row.latestSubmission)">
                  <div class="admin-section-title" style="margin-top: 12px">提交材料</div>
                  <div class="rect-files">
                    <PrivateImage
                      v-for="fileId in row.latestSubmission.fileIds"
                      :key="fileId"
                      :file-id="fileId"
                      :width="88"
                      :height="88"
                    />
                  </div>
                </template>
                <p v-else class="admin-text-muted" style="margin: 8px 0 0">本次提交未上传材料</p>
              </template>
              <p v-else class="admin-text-muted" style="margin: 0">商家尚未提交整改材料</p>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="整改任务 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.id) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="商家" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.shopName || `商家 #${displayText(row.merchantId)}` }}</template>
        </el-table-column>
        <el-table-column label="来源" width="90" align="center">
          <template #default="{ row }">
            {{ RECTIFICATION_SOURCE_LABEL[row.sourceType] || displayText(row.sourceType) }}
          </template>
        </el-table-column>
        <el-table-column label="问题描述" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.problemDesc) }}</template>
        </el-table-column>
        <el-table-column label="截止时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.deadline) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="RECTIFICATION_STATUS_LABEL"
              :type-map="RECTIFICATION_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column prop="submitCount" label="提交次数" width="90" align="center" />
        <el-table-column prop="rejectCount" label="退回次数" width="90" align="center" />
        <el-table-column label="最近提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.lastSubmitTime) }}</template>
        </el-table-column>
        <el-table-column label="最近复核结果" width="110" align="center">
          <template #default="{ row }">
            <StatusTag
              v-if="row.latestSubmission?.reviewResult"
              :value="row.latestSubmission.reviewResult"
              :map="REVIEW_RESULT_LABEL"
              :type-map="REVIEW_RESULT_TAG_TYPE"
            />
            <span v-else class="admin-text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goDetail(row)">
              {{ row.status === 'WAIT_REVIEW' ? '查看 / 复核' : '查看详情' }}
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
.rect-expand {
  padding: 8px 16px 16px;
}

.rect-files {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
