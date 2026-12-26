<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import StatusTag from '@/components/StatusTag.vue'
import { usePagedList } from '@/composables/usePagedList'
import { useAuthStore } from '@/stores/auth'
import {
  createAdmin,
  disableAdmin,
  enableAdmin,
  fetchAdmins,
  fetchAdminModuleKeys,
  resetAdminPassword,
  updateAdmin,
} from '@/api/adminAccount'
import {
  ADMIN_MODULE_KEYS,
  ADMIN_MODULE_LABEL,
  ADMIN_STATUS_LABEL,
  ADMIN_STATUS_TAG_TYPE,
  ERROR_CODES,
  toSelectOptions,
} from '@/constants/enums'
import { validateAdminPassword } from '@/utils/validators'
import { displayText, formatDateTime } from '@/utils/format'

const auth = useAuthStore()

const statusOptions = toSelectOptions(ADMIN_STATUS_LABEL)
const filters = reactive({ keyword: '', status: '' })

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
} = usePagedList(
  (params, config) => fetchAdmins(params, config),
  {
    getParams: () => ({
      keyword: filters.keyword.trim() || undefined,
      status: filters.status || undefined,
    }),
  },
)

// ===================== 模块全集 =====================
const moduleKeys = ref(ADMIN_MODULE_KEYS)
const moduleLoading = ref(false)

async function loadModules() {
  moduleLoading.value = true
  try {
    const data = await fetchAdminModuleKeys({ silentError: true })
    if (Array.isArray(data) && data.length) moduleKeys.value = data
  } catch {
    // 后端获取失败时使用本地维护的 7 个模块键
  } finally {
    moduleLoading.value = false
  }
}
loadModules()

// ===================== 新增管理员 =====================
const createVisible = ref(false)
const createSubmitting = ref(false)
const createError = ref('')
const createForm = reactive({
  username: '',
  password: '',
  realName: '',
  modules: [...ADMIN_MODULE_KEYS],
})
const createFormRef = ref(null)

const createRules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { max: 50, message: '账号最长 50 位', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        const message = validateAdminPassword(value)
        if (message) callback(new Error(message))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  realName: [{ max: 32, message: '姓名最长 32 字', trigger: 'blur' }],
  modules: [
    {
      validator: (rule, value, callback) => {
        if (!Array.isArray(value) || value.length === 0) {
          callback(new Error('请至少勾选一个模块（如需无权限账号请直接关闭弹窗并改用其他方式）'))
          return
        }
        callback()
      },
      trigger: 'change',
    },
  ],
}

function openCreate() {
  createForm.username = ''
  createForm.password = ''
  createForm.realName = ''
  createForm.modules = [...moduleKeys.value]
  createError.value = ''
  createFormRef.value?.clearValidate()
  createVisible.value = true
}

async function submitCreate() {
  if (createSubmitting.value) return
  createError.value = ''
  const valid = await createFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  createSubmitting.value = true
  try {
    await createAdmin(
      {
        username: createForm.username.trim(),
        password: createForm.password,
        realName: createForm.realName.trim() || undefined,
        modules: createForm.modules,
      },
      { silentError: true },
    )
    ElMessage.success('管理员已创建')
    createVisible.value = false
    load()
  } catch (err) {
    if (err?.code === ERROR_CODES.ADMIN_USERNAME_EXISTS) {
      createError.value = '该登录账号已存在'
    } else {
      createError.value = err?.message || '创建失败，请稍后重试'
    }
  } finally {
    createSubmitting.value = false
  }
}

// ===================== 修改管理员 =====================
const editVisible = ref(false)
const editSubmitting = ref(false)
const editError = ref('')
const editing = ref(null)
const editForm = reactive({ realName: '', modules: [] })
const editFormRef = ref(null)

const editRules = {
  realName: [{ max: 32, message: '姓名最长 32 字', trigger: 'blur' }],
  modules: [
    {
      validator: (rule, value, callback) => {
        if (!Array.isArray(value)) {
          callback()
          return
        }
        callback()
      },
      trigger: 'change',
    },
  ],
}

const editingIsSuper = computed(() => Boolean(editing.value?.superAdmin))

function openEdit(row) {
  editing.value = row
  editForm.realName = row.realName || ''
  editForm.modules = Array.isArray(row.modules) ? [...row.modules] : []
  editError.value = ''
  editFormRef.value?.clearValidate()
  editVisible.value = true
}

async function submitEdit() {
  if (editSubmitting.value) return
  editError.value = ''
  const valid = await editFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  editSubmitting.value = true
  try {
    const payload = {}
    if (editForm.realName !== (editing.value?.realName || '')) {
      payload.realName = editForm.realName.trim()
    }
    if (!editingIsSuper.value) {
      payload.modules = [...editForm.modules]
    }
    await updateAdmin(editing.value.adminId, payload, { silentError: true })
    ElMessage.success('管理员信息已更新')
    editVisible.value = false
    load()
  } catch (err) {
    editError.value = err?.message || '修改失败，请稍后重试'
  } finally {
    editSubmitting.value = false
  }
}

// ===================== 启用 / 停用 =====================
const statusTarget = ref(null)
const statusDialog = ref(false)
const statusSubmitting = ref(false)
const statusAction = ref('')

const isSelf = (row) => String(row.adminId) === String(auth.adminId)

function openStatus(row, action) {
  if (action === 'disable' && isSelf(row)) {
    ElMessage.warning('不能停用自己')
    return
  }
  statusTarget.value = row
  statusAction.value = action
  statusDialog.value = true
}

async function confirmStatus() {
  if (!statusTarget.value) return
  statusSubmitting.value = true
  try {
    if (statusAction.value === 'disable') {
      await disableAdmin(statusTarget.value.adminId)
      ElMessage.success('管理员已停用，其已签发令牌全部失效')
    } else {
      await enableAdmin(statusTarget.value.adminId)
      ElMessage.success('管理员已启用')
    }
    statusDialog.value = false
    load()
  } catch (err) {
    ElMessage.error(err?.message || '操作失败，请稍后重试')
    load()
  } finally {
    statusSubmitting.value = false
  }
}

// ===================== 重置密码 =====================
const resetTarget = ref(null)
const resetDialog = ref(false)
const resetSubmitting = ref(false)
const resetError = ref('')
const resetForm = reactive({ newPassword: '', reason: '' })
const resetFormRef = ref(null)

const resetRules = {
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        const message = validateAdminPassword(value)
        if (message) callback(new Error(message))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  reason: [{ required: true, message: '必须填写重置理由', trigger: 'blur' }],
}

function openReset(row) {
  if (isSelf(row)) {
    ElMessage.warning('不能重置自己的密码，请使用右上角“修改密码”')
    return
  }
  resetTarget.value = row
  resetForm.newPassword = ''
  resetForm.reason = ''
  resetError.value = ''
  resetFormRef.value?.clearValidate()
  resetDialog.value = true
}

async function submitReset() {
  if (resetSubmitting.value) return
  resetError.value = ''
  const valid = await resetFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  try {
    await ElMessageBox.confirm(
      `重置后「${resetTarget.value.realName || resetTarget.value.username}」的所有已签发令牌立即失效，将被强制重新登录。\n确定重置密码吗？`,
      '重置密码',
      { type: 'warning', confirmButtonText: '确认重置', cancelButtonText: '取消' },
    )
  } catch {
    return
  }

  resetSubmitting.value = true
  try {
    await resetAdminPassword(
      resetTarget.value.adminId,
      { newPassword: resetForm.newPassword, reason: resetForm.reason.trim() },
      { silentError: true },
    )
    ElMessage.success('密码已重置，目标管理员需重新登录')
    resetDialog.value = false
  } catch (err) {
    resetError.value = err?.message || '重置失败，请稍后重试'
  } finally {
    resetSubmitting.value = false
  }
}

function handleSearch() {
  search()
}

function handleReset() {
  filters.keyword = ''
  filters.status = ''
  search()
}

function moduleLabels(modules) {
  if (!Array.isArray(modules) || modules.length === 0) return '无模块权限'
  return modules.map((key) => ADMIN_MODULE_LABEL[key] || key).join('、')
}

const statusConfirmTitle = computed(() =>
  statusAction.value === 'disable' ? '停用管理员' : '启用管理员',
)

const statusConfirmMessage = computed(() => {
  if (!statusTarget.value) return ''
  const name = statusTarget.value.realName || statusTarget.value.username
  return statusAction.value === 'disable'
    ? `停用后「${name}」将立即无法登录管理端，其已签发令牌全部失效。\n确定停用吗？`
    : `启用后「${name}」可以重新登录管理端。\n确定启用吗？`
})
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="管理员账号"
      subtitle="仅超级管理员可见；可创建普通管理员、分配模块权限、启用停用与重置密码"
    >
      <el-button type="primary" :icon="Plus" @click="openCreate">新增管理员</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-filter-card">
      <el-form :model="filters" inline class="admin-filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="filters.keyword"
            placeholder="账号 / 姓名"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 150px" @change="handleSearch">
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
        <span>共 {{ total }} 个管理员账号</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState v-else-if="loaded && !loading && list.length === 0" description="暂无管理员账号" />
      <el-table v-else v-loading="loading" :data="list" border stripe row-key="adminId">
        <el-table-column label="账号" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.username }}</span>
            <el-tag v-if="row.superAdmin" type="warning" size="small" style="margin-left: 6px">超级管理员</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="realName" label="姓名" width="110" show-overflow-tooltip />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="ADMIN_STATUS_LABEL"
              :type-map="ADMIN_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="模块权限" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ moduleLabels(row.modules) }}</template>
        </el-table-column>
        <el-table-column label="最近登录" width="170">
          <template #default="{ row }">{{ formatDateTime(row.lastLoginTime) }}</template>
        </el-table-column>
        <el-table-column prop="lastLoginIp" label="最近登录 IP" width="130" />
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="openEdit(row)">修改</el-button>
            <el-button
              v-if="row.status === 'ENABLED' && !row.superAdmin"
              type="danger"
              link
              @click="openStatus(row, 'disable')"
            >
              停用
            </el-button>
            <el-button
              v-if="row.status === 'DISABLED'"
              type="success"
              link
              @click="openStatus(row, 'enable')"
            >
              启用
            </el-button>
            <el-button type="warning" link @click="openReset(row)">重置密码</el-button>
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

    <!-- 新增管理员 -->
    <el-dialog
      v-model="createVisible"
      title="新增管理员"
      width="560px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert v-if="createError" :title="createError" type="error" :closable="false" show-icon style="margin-bottom: 12px" />
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="100px">
        <el-form-item label="登录账号" prop="username">
          <el-input v-model="createForm.username" maxlength="50" placeholder="登录账号（唯一）" :disabled="createSubmitting" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input
            v-model="createForm.password"
            type="password"
            show-password
            maxlength="64"
            placeholder="8–64 位 ASCII 可见字符，含字母和数字"
            :disabled="createSubmitting"
          />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="createForm.realName" maxlength="32" placeholder="选填" :disabled="createSubmitting" />
        </el-form-item>
        <el-form-item label="模块权限" prop="modules">
          <el-checkbox-group v-model="createForm.modules" :disabled="createSubmitting">
            <el-checkbox v-for="key in moduleKeys" :key="key" :value="key">
              {{ ADMIN_MODULE_LABEL[key] || key }}
            </el-checkbox>
          </el-checkbox-group>
          <div class="admin-form-tip">
            不勾选任何模块表示无模块权限；超级管理员身份不能通过此接口授予。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="createSubmitting" @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createSubmitting" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <!-- 修改管理员 -->
    <el-dialog
      v-model="editVisible"
      title="修改管理员"
      width="560px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert v-if="editError" :title="editError" type="error" :closable="false" show-icon style="margin-bottom: 12px" />
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="100px">
        <el-form-item label="登录账号">
          <el-input :model-value="editing?.username" disabled />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="editForm.realName" maxlength="32" :disabled="editSubmitting" />
        </el-form-item>
        <el-form-item label="模块权限" prop="modules">
          <template v-if="editingIsSuper">
            <el-tag type="info">超级管理员固定拥有全部模块权限</el-tag>
          </template>
          <template v-else>
            <el-checkbox-group v-model="editForm.modules" :disabled="editSubmitting">
              <el-checkbox v-for="key in moduleKeys" :key="key" :value="key">
                {{ ADMIN_MODULE_LABEL[key] || key }}
              </el-checkbox>
            </el-checkbox-group>
            <div class="admin-form-tip">
              取消全部勾选并保存，表示清空该管理员的模块权限。
            </div>
          </template>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="editSubmitting" @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSubmitting" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 启用 / 停用确认 -->
    <el-dialog
      v-model="statusDialog"
      :title="statusConfirmTitle"
      width="460px"
      :close-on-click-modal="false"
      append-to-body
    >
      <p class="admin-confirm-text">{{ statusConfirmMessage }}</p>
      <template #footer>
        <el-button :disabled="statusSubmitting" @click="statusDialog = false">取消</el-button>
        <el-button
          :type="statusAction === 'disable' ? 'danger' : 'primary'"
          :loading="statusSubmitting"
          @click="confirmStatus"
        >
          确定
        </el-button>
      </template>
    </el-dialog>

    <!-- 重置密码 -->
    <el-dialog
      v-model="resetDialog"
      title="重置密码"
      width="520px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert v-if="resetError" :title="resetError" type="error" :closable="false" show-icon style="margin-bottom: 12px" />
      <el-form ref="resetFormRef" :model="resetForm" :rules="resetRules" label-width="100px">
        <el-form-item label="目标账号">
          <el-input :model-value="resetTarget?.username" disabled />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="resetForm.newPassword"
            type="password"
            show-password
            maxlength="64"
            placeholder="8–64 位 ASCII 可见字符，含字母和数字"
            :disabled="resetSubmitting"
          />
        </el-form-item>
        <el-form-item label="重置理由" prop="reason">
          <el-input
            v-model="resetForm.reason"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="必填，将记入审计日志"
            :disabled="resetSubmitting"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="resetSubmitting" @click="resetDialog = false">取消</el-button>
        <el-button type="danger" :loading="resetSubmitting" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-form-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-top: 4px;
}

.admin-confirm-text {
  margin: 0;
  line-height: 1.7;
  white-space: pre-wrap;
  color: #303133;
}
</style>
