<script setup>
import { Refresh } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import { usePagedList } from '@/composables/usePagedList'
import { fetchPendingApplications } from '@/api/merchant'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()

// 接口只支持分页，不支持关键词/品类/状态筛选（后端缺口），因此不提供筛选框
const {
  page,
  size,
  total,
  list,
  loading,
  error,
  loaded,
  load,
  setPage,
  setSize,
} = usePagedList(fetchPendingApplications)

function goAudit(row) {
  router.push(`/merchant-audit/${encodeURIComponent(row.applicationId)}`)
}

function rowClassName({ row }) {
  return row.overdue ? 'pending-row--overdue' : ''
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="商家审核"
      subtitle="按提交时间升序展示待审核申请，等待超过 48 小时的申请会标红"
    >
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 条待审核申请</span>
        <span class="admin-text-muted">接口不支持按经营品类筛选</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState
        v-else-if="loaded && !loading && list.length === 0"
        description="暂无待审核商家"
      />
      <el-table
        v-else
        v-loading="loading"
        :data="list"
        border
        stripe
        row-key="applicationId"
        :row-class-name="rowClassName"
      >
        <el-table-column label="申请 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.applicationId) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="shopName" label="摊位名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="operatorName" label="经营者" width="120" show-overflow-tooltip />
        <el-table-column label="提交版本" width="100" align="center">
          <template #default="{ row }">第 {{ displayText(row.submitVersion) }} 版</template>
        </el-table-column>
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
        </el-table-column>
        <el-table-column label="已等待" width="130">
          <template #default="{ row }">
            <span :class="{ 'pending-wait--overdue': row.overdue }">
              {{ displayText(row.waitHours) }} 小时
            </span>
            <el-tag v-if="row.overdue" type="danger" size="small" style="margin-left: 6px">
              超过 48 小时
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="商家 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.merchantId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goAudit(row)">查看 / 审核</el-button>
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
.pending-wait--overdue {
  color: #f56c6c;
  font-weight: 600;
}

:deep(.pending-row--overdue td.el-table__cell) {
  background: #fef0f0;
}
</style>
