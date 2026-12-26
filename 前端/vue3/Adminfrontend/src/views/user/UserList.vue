<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CopyDocument, Download, Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import ReasonConfirmDialog from '@/components/ReasonConfirmDialog.vue'
import { usePagedList } from '@/composables/usePagedList'
import {
  banUser,
  changeUserPhone,
  closeUser,
  exportUsers,
  fetchUsers,
  unbanUser,
  viewUserPhone,
} from '@/api/user'
import {
  ACCOUNT_STATUS_LABEL,
  ACCOUNT_STATUS_TAG_TYPE,
  ERROR_CODES,
  MERCHANT_STATUS_LABEL,
  MERCHANT_STATUS_TAG_TYPE,
  toSelectOptions,
} from '@/constants/enums'
import { copyText } from '@/utils/clipboard'
import { saveBlob } from '@/utils/download'
import { displayText, formatDateTime } from '@/utils/format'
import { isValidPhone } from '@/utils/validators'

const statusOptions = toSelectOptions(ACCOUNT_STATUS_LABEL)

const filters = reactive({
  keyword: '',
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
} = usePagedList(fetchUsers, {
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

function userLabel(row) {
  return row.nickname || `账号 #${displayText(row.accountId)}`
}

// ===================== 查看完整手机号 =====================
const phoneDialog = ref(false)
const phoneTarget = ref(null)
const phoneLoading = ref(false)
const phoneValue = ref('')
const phoneCopied = ref(false)

const canViewPhone = computed(() => Boolean(phoneTarget.value))

async function submitViewPhone(reason) {
  phoneLoading.value = true
  try {
    const phone = await viewUserPhone(phoneTarget.value.accountId, reason, { silentError: true })
    phoneValue.value = typeof phone === 'string' ? phone : String(phone ?? '')
    phoneCopied.value = false
    return undefined
  } finally {
    phoneLoading.value = false
  }
}

function openPhoneDialog(row) {
  phoneTarget.value = row
  phoneValue.value = ''
  phoneCopied.value = false
  phoneDialog.value = true
}

async function copyPhone() {
  const ok = await copyText(phoneValue.value)
  phoneCopied.value = ok
  if (ok) ElMessage.success('已复制手机号')
  else ElMessage.error('复制失败，请手动选择文本复制')
}

function handlePhoneDialogClosed() {
  // 关闭弹窗后不保留明文手机号
  phoneValue.value = ''
  phoneCopied.value = false
  phoneTarget.value = null
}

// ===================== 封禁 / 解封 / 注销 =====================
const actionDialog = ref(false)
const actionType = ref('')
const actionTarget = ref(null)
const actionSubmitting = ref(false)

const actionTitle = computed(() => {
  switch (actionType.value) {
    case 'ban':
      return '封禁账号'
    case 'unban':
      return '解封账号'
    case 'close':
      return '注销账号'
    default:
      return '确认操作'
  }
})

const actionMessage = computed(() => {
  if (!actionTarget.value) return ''
  const name = userLabel(actionTarget.value)
  switch (actionType.value) {
    case 'ban':
      return `封禁后「${name}」将同时失去用户与商家两个身份的访问权限。\n确定封禁吗？`
    case 'unban':
      return `解封后「${name}」恢复正常使用。\n确定解封吗？`
    case 'close':
      return `注销后「${name}」不可再登录，历史订单与投诉数据保留。\n该操作不可撤销，确定注销吗？`
    default:
      return ''
  }
})

function openAction(row, type) {
  actionTarget.value = row
  actionType.value = type
  actionDialog.value = true
}

async function submitAction(reason) {
  actionSubmitting.value = true
  try {
    const id = actionTarget.value.accountId
    if (actionType.value === 'ban') {
      await banUser(id, reason, { silentError: true })
      ElMessage.success('账号已封禁')
    } else if (actionType.value === 'unban') {
      await unbanUser(id, reason, { silentError: true })
      ElMessage.success('账号已解封')
    } else if (actionType.value === 'close') {
      await closeUser(id, reason, { silentError: true })
      ElMessage.success('账号已注销')
    }
    actionDialog.value = false
    load()
  } catch (err) {
    if (err?.code === ERROR_CODES.ACCOUNT_STATUS_ILLEGAL) {
      ElMessage.error('账号状态不允许该操作，请刷新后重试')
      actionDialog.value = false
      load()
      return
    }
    throw err
  } finally {
    actionSubmitting.value = false
  }
}

// ===================== 修改手机号 =====================
const phoneEditDialog = ref(false)
const phoneEditTarget = ref(null)
const phoneEditSubmitting = ref(false)
const phoneEditError = ref('')
const phoneEditFormRef = ref(null)
const phoneEditForm = reactive({
  phone: '',
  reason: '',
})

const phoneEditRules = {
  phone: [
    { required: true, message: '请输入新手机号', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!isValidPhone(value)) {
          callback(new Error('手机号格式不正确'))
          return
        }
        callback()
      },
      trigger: 'blur',
    },
  ],
  reason: [
    { required: true, message: '必须填写修改理由', trigger: 'blur' },
    { max: 255, message: '理由最长 255 字', trigger: 'blur' },
  ],
}

function openPhoneEdit(row) {
  phoneEditTarget.value = row
  phoneEditForm.phone = ''
  phoneEditForm.reason = ''
  phoneEditError.value = ''
  phoneEditDialog.value = true
}

async function submitPhoneEdit() {
  if (phoneEditSubmitting.value) return
  phoneEditError.value = ''
  const valid = await phoneEditFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  phoneEditSubmitting.value = true
  try {
    await changeUserPhone(
      phoneEditTarget.value.accountId,
      { phone: phoneEditForm.phone.trim(), reason: phoneEditForm.reason.trim() },
      { silentError: true },
    )
    ElMessage.success('手机号已修改')
    phoneEditDialog.value = false
    load()
  } catch (err) {
    if (err?.code === 40001 || /已被.*绑定|已绑定/.test(err?.message || '')) {
      phoneEditError.value = err.message || '该手机号已绑定其他账号'
    } else {
      phoneEditError.value = err?.message || '修改失败，请稍后重试'
    }
  } finally {
    phoneEditSubmitting.value = false
  }
}

// ===================== 导出 =====================
const exportDialog = ref(false)
const exportSubmitting = ref(false)

async function submitExport(reason) {
  exportSubmitting.value = true
  try {
    const blob = await exportUsers(
      {
        keyword: filters.keyword.trim() || undefined,
        status: filters.status || undefined,
      },
      reason,
      { silentError: true },
    )
    saveBlob(blob, 'users.csv')
    ElMessage.success('用户数据已导出')
  } finally {
    exportSubmitting.value = false
  }
}

function canBan(row) {
  return row.status === 'NORMAL'
}

function canUnban(row) {
  return row.status === 'BANNED'
}

function canClose(row) {
  return row.status === 'NORMAL' || row.status === 'BANNED'
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="用户管理"
      subtitle="查看用户资料并执行封禁、解封、手机号维护与注销等敏感操作（均需填写理由并写入审计）"
    >
      <el-button :icon="Download" @click="exportDialog = true">导出用户</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="filters.keyword"
            placeholder="昵称（模糊）/ 完整手机号（精确）"
            clearable
            style="width: 260px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="账号状态">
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
        <span>共 {{ total }} 个用户账号</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无用户数据" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="accountId">
        <el-table-column label="头像" width="70" align="center">
          <template #default="{ row }">
            <el-image
              v-if="row.avatar"
              :src="row.avatar"
              :preview-src-list="[row.avatar]"
              preview-teleported
              hide-on-click-modal
              fit="cover"
              style="width: 36px; height: 36px; border-radius: 50%"
            >
              <template #error>
                <span class="admin-text-muted" style="font-size: 12px">无图</span>
              </template>
            </el-image>
            <span v-else class="admin-text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="昵称" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ userLabel(row) }}</template>
        </el-table-column>
        <el-table-column label="账号 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.accountId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="手机号（脱敏）" width="130">
          <template #default="{ row }">{{ displayText(row.phone) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="ACCOUNT_STATUS_LABEL"
              :type-map="ACCOUNT_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="状态原因" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.statusReason) }}</template>
        </el-table-column>
        <el-table-column label="注册时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.registerTime) }}</template>
        </el-table-column>
        <el-table-column label="最近登录" width="170">
          <template #default="{ row }">{{ formatDateTime(row.lastLoginTime) }}</template>
        </el-table-column>
        <el-table-column prop="orderCount" label="订单数" width="85" align="right" />
        <el-table-column prop="complaintCount" label="投诉数" width="85" align="right" />
        <el-table-column label="关联商家" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <template v-if="row.merchantId">
              <span>{{ row.shopName || `商家 #${row.merchantId}` }}</span>
              <StatusTag
                v-if="row.merchantStatus"
                :value="row.merchantStatus"
                :map="MERCHANT_STATUS_LABEL"
                :type-map="MERCHANT_STATUS_TAG_TYPE"
                style="margin-left: 6px"
              />
            </template>
            <span v-else class="admin-text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="330" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="openPhoneDialog(row)">查看手机号</el-button>
            <el-button type="primary" link @click="openPhoneEdit(row)">修改手机号</el-button>
            <el-button v-if="canBan(row)" type="danger" link @click="openAction(row, 'ban')">封禁</el-button>
            <el-button v-if="canUnban(row)" type="success" link @click="openAction(row, 'unban')">解封</el-button>
            <el-button v-if="canClose(row)" type="danger" link @click="openAction(row, 'close')">注销</el-button>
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

    <!-- 查看完整手机号：理由确认后展示 -->
    <ReasonConfirmDialog
      v-model="phoneDialog"
      title="查看完整手机号"
      :message="`查看「${phoneTarget ? userLabel(phoneTarget) : ''}」的完整手机号属于敏感操作，将记入审计日志。`"
      confirm-text="查看"
      reason-label="查看理由"
      reason-placeholder="例如：处理投诉需联系用户"
      :submit-handler="submitViewPhone"
      @confirmed="phoneDialog = false"
    />

    <el-dialog
      :model-value="Boolean(phoneValue)"
      title="完整手机号"
      width="420px"
      append-to-body
      @update:model-value="(visible) => { if (!visible) handlePhoneDialogClosed() }"
      @closed="handlePhoneDialogClosed"
    >
      <div class="phone-result">
        <span class="phone-result__value admin-mono">{{ phoneValue }}</span>
        <el-button :icon="CopyDocument" size="small" @click="copyPhone">
          {{ phoneCopied ? '已复制' : '复制' }}
        </el-button>
      </div>
      <div class="admin-text-muted" style="font-size: 12px; margin-top: 12px">
        手机号仅在当前弹窗展示，关闭后不会保留。
      </div>
    </el-dialog>

    <!-- 封禁 / 解封 / 注销 -->
    <ReasonConfirmDialog
      v-model="actionDialog"
      :title="actionTitle"
      :message="actionMessage"
      :confirm-text="actionTitle"
      :danger="actionType !== 'unban'"
      reason-label="操作理由"
      reason-placeholder="必填，将记入审计日志"
      :loading="actionSubmitting"
      :submit-handler="submitAction"
    />

    <!-- 修改手机号 -->
    <el-dialog
      v-model="phoneEditDialog"
      title="修改手机号"
      width="520px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="phoneEditError"
        :title="phoneEditError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="请先完成人工核验；修改后该手机号可用于登录与找回。"
        style="margin-bottom: 12px"
      />
      <el-form
        ref="phoneEditFormRef"
        :model="phoneEditForm"
        :rules="phoneEditRules"
        label-width="100px"
      >
        <el-form-item label="目标用户">
          <el-input :model-value="phoneEditTarget ? userLabel(phoneEditTarget) : ''" disabled />
        </el-form-item>
        <el-form-item label="新手机号" prop="phone">
          <el-input
            v-model="phoneEditForm.phone"
            maxlength="11"
            placeholder="11 位手机号"
            :disabled="phoneEditSubmitting"
          />
        </el-form-item>
        <el-form-item label="修改理由" prop="reason">
          <el-input
            v-model="phoneEditForm.reason"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="必填，将记入审计日志"
            :disabled="phoneEditSubmitting"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="phoneEditSubmitting" @click="phoneEditDialog = false">取消</el-button>
        <el-button type="primary" :loading="phoneEditSubmitting" @click="submitPhoneEdit">
          确认修改
        </el-button>
      </template>
    </el-dialog>

    <!-- 导出用户 -->
    <ReasonConfirmDialog
      v-model="exportDialog"
      title="导出用户数据"
      message="将按当前筛选条件导出用户 CSV（手机号脱敏，最多 10000 条）。导出属于敏感操作，将记入审计日志。"
      confirm-text="导出"
      reason-label="导出理由"
      reason-placeholder="例如：月度对账"
      :submit-handler="submitExport"
    />
  </div>
</template>

<style scoped>
.phone-result {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.phone-result__value {
  font-size: 22px;
  letter-spacing: 1px;
  color: #303133;
}
</style>
