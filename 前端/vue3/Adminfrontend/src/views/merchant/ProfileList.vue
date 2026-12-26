<script setup>
import { onMounted, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import { usePagedList } from '@/composables/usePagedList'
import { useDictStore } from '@/stores/dict'
import { fetchMerchants } from '@/api/merchant'
import {
  MERCHANT_STATUS_LABEL,
  MERCHANT_STATUS_TAG_TYPE,
  toSelectOptions,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const router = useRouter()
const dict = useDictStore()

const filters = reactive({
  keyword: '',
  status: '',
})

const merchantStatusOptions = toSelectOptions(MERCHANT_STATUS_LABEL)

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
} = usePagedList(fetchMerchants, {
  getParams: () => ({
    keyword: filters.keyword.trim() || undefined,
    status: filters.status || undefined,
  }),
})

function handleSearch() {
  search()
}

function handleReset() {
  filters.keyword = ''
  filters.status = ''
  search()
}

function goDetail(row) {
  router.push(`/merchants/${encodeURIComponent(row.id)}`)
}

onMounted(() => {
  // 列表需要展示品类/区域中文名，确保字典已加载（失败不阻塞列表）
  dict.ensure('MERCHANT_CATEGORY').catch(() => {})
  dict.ensure('BUSINESS_AREA').catch(() => {})
})
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="商家档案"
      subtitle="按摊位名称或状态查询商家档案；注册时间、订单数等字段后端列表暂未提供"
    />

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="摊位名称">
          <el-input
            v-model="filters.keyword"
            placeholder="输入摊位名称关键字"
            clearable
            style="width: 220px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="商家状态">
          <el-select
            v-model="filters.status"
            placeholder="全部状态"
            clearable
            style="width: 180px"
            @change="handleSearch"
          >
            <el-option
              v-for="item in merchantStatusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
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
        <span>共 {{ total }} 条商家记录</span>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无商家数据" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="id">
        <el-table-column label="头像" width="72" align="center">
          <template #default="{ row }">
            <el-image
              v-if="row.avatar"
              :src="row.avatar"
              :preview-src-list="[row.avatar]"
              preview-teleported
              hide-on-click-modal
              fit="cover"
              style="width: 40px; height: 40px; border-radius: 4px"
            >
              <template #error>
                <span class="admin-text-muted" style="font-size: 12px">无图</span>
              </template>
            </el-image>
            <span v-else class="admin-text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="shopName" label="摊位名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="品类" width="100" align="center">
          <template #default="{ row }">
            {{ row.categoryCode ? dict.labelOf('MERCHANT_CATEGORY', row.categoryCode) : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="区域" width="100" align="center">
          <template #default="{ row }">
            {{ row.areaCode ? dict.labelOf('BUSINESS_AREA', row.areaCode) : '—' }}
          </template>
        </el-table-column>
        <el-table-column prop="operatorName" label="经营者" width="110" show-overflow-tooltip />
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
        <el-table-column prop="locationAddress" label="地址" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="MERCHANT_STATUS_LABEL"
              :type-map="MERCHANT_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="位置更新时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.locationUpdateTime) }}</template>
        </el-table-column>
        <el-table-column label="商家 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.id) }}</span>
          </template>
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
