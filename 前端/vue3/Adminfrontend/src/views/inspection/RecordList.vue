<script setup>
import { onMounted, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import { usePagedList } from '@/composables/usePagedList'
import { useDictStore } from '@/stores/dict'
import { fetchInspectionRecords } from '@/api/inspection'
import {
  INSPECTION_RECORD_RESULT_LABEL,
  INSPECTION_RECORD_RESULT_TAG_TYPE,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()
const dict = useDictStore()

const resultOptions = toSelectOptions(INSPECTION_RECORD_RESULT_LABEL)
const filters = reactive({
  merchantId: '',
  planId: '',
  result: '',
  dateRange: [],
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
} = usePagedList(fetchInspectionRecords, {
  getParams: () => ({
    merchantId: filters.merchantId.trim() || undefined,
    planId: filters.planId.trim() || undefined,
    result: filters.result || undefined,
    start: filters.dateRange?.[0] || undefined,
    end: filters.dateRange?.[1] || undefined,
  }),
})

function handleSearch() {
  search()
}

function handleReset() {
  filters.merchantId = ''
  filters.planId = ''
  filters.result = ''
  filters.dateRange = []
  search()
}

function goDetail(row) {
  router.push(`/inspection/records/${encodeURIComponent(row.id)}`)
}

onMounted(() => {
  dict.ensure('MERCHANT_CATEGORY').catch(() => {})
})
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="巡检记录"
      subtitle="管理端回看历史巡检记录（按巡检时间倒序）；录入入口在巡检计划列表"
    >
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="商家 ID">
          <el-input
            v-model="filters.merchantId"
            placeholder="商家 ID（字符串）"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="计划 ID">
          <el-input
            v-model="filters.planId"
            placeholder="计划 ID（字符串）"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="巡检结论">
          <el-select v-model="filters.result" placeholder="全部结论" clearable style="width: 140px" @change="handleSearch">
            <el-option v-for="item in resultOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="巡检时间">
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 260px"
            @change="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ total }} 条巡检记录</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无巡检记录" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column label="记录 ID" width="190">
          <template #default="{ row }"><span class="admin-mono">{{ displayText(row.id) }}</span></template>
        </el-table-column>
        <el-table-column label="商家" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.shopName || `商家 #${displayText(row.merchantId)}` }}</template>
        </el-table-column>
        <el-table-column label="计划 ID" width="190">
          <template #default="{ row }"><span class="admin-mono">{{ displayText(row.planId) }}</span></template>
        </el-table-column>
        <el-table-column label="巡检人" width="120" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.inspectorName || (row.inspectorId ? `管理员 #${row.inspectorId}` : '—') }}
          </template>
        </el-table-column>
        <el-table-column label="巡检时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.inspectTime) }}</template>
        </el-table-column>
        <el-table-column label="结论" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.result"
              :map="INSPECTION_RECORD_RESULT_LABEL"
              :type-map="INSPECTION_RECORD_RESULT_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="评分" width="80" align="center">
          <template #default="{ row }">{{ displayText(row.score) }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.remark) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="goDetail(row)">查看详情</el-button>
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
