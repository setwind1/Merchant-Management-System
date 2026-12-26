<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Bottom, Plus, Refresh, Top, View } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import StatusTag from '@/components/StatusTag.vue'
import {
  createInspectionTemplate,
  fetchInspectionTemplateItems,
  fetchInspectionTemplates,
  updateInspectionTemplate,
} from '@/api/inspection'
import {
  INSPECTION_TEMPLATE_STATUS_LABEL,
  INSPECTION_TEMPLATE_STATUS_TAG_TYPE,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const loading = ref(false)
const error = ref('')
const loaded = ref(false)
const templates = ref([])

const drawerVisible = ref(false)
const drawerTitle = ref('模板巡检项')
const itemsLoading = ref(false)
const itemsError = ref('')
const items = ref([])
const activeTemplateId = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchInspectionTemplates({ silentError: true })
    templates.value = Array.isArray(data) ? data : []
    loaded.value = true
  } catch (err) {
    templates.value = []
    loaded.value = true
    error.value = err?.message || '巡检模板加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function loadItems() {
  if (!activeTemplateId.value) return
  itemsError.value = ''
  itemsLoading.value = true
  try {
    const data = await fetchInspectionTemplateItems(activeTemplateId.value, {
      silentError: true,
    })
    items.value = Array.isArray(data) ? data : []
  } catch (err) {
    items.value = []
    itemsError.value = err?.message || '巡检项加载失败'
  } finally {
    itemsLoading.value = false
  }
}

function openItems(row) {
  activeTemplateId.value = row.id
  drawerTitle.value = `模板巡检项 · ${row.name || row.id}`
  drawerVisible.value = true
  items.value = []
  loadItems()
}

// ===================== 新建 / 编辑模板 =====================
const editVisible = ref(false)
const editSubmitting = ref(false)
const editError = ref('')
const editFormRef = ref(null)
const editingId = ref('')
const editForm = reactive({
  name: '',
  remark: '',
  items: [],
})

const editRules = {
  name: [
    { required: true, message: '请输入模板名称', trigger: 'blur' },
    { max: 50, message: '模板名称最长 50 字', trigger: 'blur' },
  ],
  remark: [{ max: 255, message: '说明最长 255 字', trigger: 'blur' }],
}

const editTitle = ref('新建巡检模板')

function openCreate() {
  editingId.value = ''
  editTitle.value = '新建巡检模板'
  editForm.name = ''
  editForm.remark = ''
  editForm.items = [createEmptyItem(0)]
  editError.value = ''
  editVisible.value = true
}

function createEmptyItem(sortNo) {
  return {
    itemName: '',
    standard: '',
    sortNo,
  }
}

async function openEdit(row) {
  editingId.value = String(row.id)
  editTitle.value = `编辑巡检模板 · ${row.name || row.id}`
  editForm.name = row.name || ''
  editForm.remark = row.remark || ''
  editError.value = ''
  // 修改时整组替换巡检项，必须先加载现有巡检项作为表单初值
  editForm.items = []
  editVisible.value = true
  try {
    const data = await fetchInspectionTemplateItems(row.id, { silentError: true })
    editForm.items = (Array.isArray(data) ? data : []).map((item, index) => ({
      itemName: item.itemName || '',
      standard: item.standard || '',
      sortNo: item.sortNo ?? index,
    }))
    if (editForm.items.length === 0) {
      editForm.items = [createEmptyItem(0)]
    }
  } catch (err) {
    editError.value = err?.message || '巡检项加载失败'
  }
}

function addItem() {
  editForm.items.push(createEmptyItem(editForm.items.length))
}

function removeItem(index) {
  if (editForm.items.length <= 1) {
    ElMessage.warning('至少保留一个巡检项')
    return
  }
  editForm.items.splice(index, 1)
  renumberItems()
}

function moveItem(index, direction) {
  const target = direction === 'up' ? index - 1 : index + 1
  if (target < 0 || target >= editForm.items.length) return
  const current = editForm.items[index]
  editForm.items[index] = editForm.items[target]
  editForm.items[target] = current
  renumberItems()
}

function renumberItems() {
  editForm.items.forEach((item, index) => {
    item.sortNo = index
  })
}

async function submitEdit() {
  if (editSubmitting.value) return
  editError.value = ''

  const valid = await editFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  // 前端过滤空项，避免提交空巡检项名称导致后端 10001
  const filledItems = editForm.items.filter((item) => item.itemName.trim())
  if (filledItems.length === 0) {
    editError.value = '请至少填写一个巡检项名称'
    return
  }
  if (editForm.items.some((item) => item.itemName.length > 50)) {
    editError.value = '巡检项名称最长 50 字'
    return
  }
  if (editForm.items.some((item) => item.standard.length > 255)) {
    editError.value = '检查标准最长 255 字'
    return
  }

  const payload = {
    name: editForm.name.trim(),
    remark: editForm.remark.trim() || undefined,
    items: filledItems.map((item, index) => ({
      itemName: item.itemName.trim(),
      standard: item.standard.trim() || undefined,
      sortNo: index,
    })),
  }

  if (editingId.value) {
    try {
      await ElMessageBox.confirm(
        '保存修改会整组替换该模板的巡检项（先删除旧项再按本次内容重建）。\n确定保存吗？',
        '保存巡检模板',
        { type: 'warning', confirmButtonText: '确认保存', cancelButtonText: '取消' },
      )
    } catch {
      return
    }
  }

  editSubmitting.value = true
  try {
    if (editingId.value) {
      await updateInspectionTemplate(editingId.value, payload, { silentError: true })
      ElMessage.success('巡检模板已更新')
    } else {
      await createInspectionTemplate(payload, { silentError: true })
      ElMessage.success('巡检模板已创建')
    }
    editVisible.value = false
    await load()
    if (drawerVisible.value && String(activeTemplateId.value) === editingId.value) {
      await loadItems()
    }
  } catch (err) {
    editError.value = err?.message || '保存失败，请稍后重试'
  } finally {
    editSubmitting.value = false
  }
}
</script>

<template>
  <div class="admin-page">
    <PageHeader
      title="巡检模板"
      subtitle="维护巡检模板与巡检项；修改保存会整组替换巡检项，系统不提供删除模板功能"
    >
      <el-button type="primary" :icon="Plus" @click="openCreate">新建模板</el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </PageHeader>

    <div class="admin-card">
      <div class="admin-table-toolbar">
        <span>共 {{ templates.length }} 个巡检模板</span>
      </div>

      <ErrorState v-if="error" :message="error" @retry="load" />
      <EmptyState
        v-else-if="loaded && !loading && templates.length === 0"
        description="暂无巡检模板，点击右上角新建"
      />
      <el-table v-else v-loading="loading" :data="templates" border stripe row-key="id">
        <el-table-column label="模板 ID" width="190">
          <template #default="{ row }">
            <span class="admin-mono">{{ displayText(row.id) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="模板名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="说明" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.remark) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag
              :value="row.status"
              :map="INSPECTION_TEMPLATE_STATUS_LABEL"
              :type-map="INSPECTION_TEMPLATE_STATUS_TAG_TYPE"
            />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link :icon="View" @click="openItems(row)">巡检项</el-button>
            <el-button type="primary" link @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 巡检项查看抽屉 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="55%" destroy-on-close>
      <ErrorState v-if="itemsError" :message="itemsError" @retry="loadItems" />
      <div v-else v-loading="itemsLoading">
        <EmptyState v-if="!itemsLoading && items.length === 0" description="该模板暂无巡检项" />
        <el-table v-else :data="items" border size="small">
          <el-table-column prop="sortNo" label="排序" width="70" align="center" />
          <el-table-column prop="itemName" label="巡检项名称" width="180" show-overflow-tooltip />
          <el-table-column label="检查标准" min-width="240">
            <template #default="{ row }">{{ displayText(row.standard) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </el-drawer>

    <!-- 新建 / 编辑模板 -->
    <el-dialog
      v-model="editVisible"
      :title="editTitle"
      width="720px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="editError"
        :title="editError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="100px">
        <el-form-item label="模板名称" prop="name">
          <el-input
            v-model="editForm.name"
            maxlength="50"
            show-word-limit
            placeholder="例如：常规巡检模板"
            :disabled="editSubmitting"
          />
        </el-form-item>
        <el-form-item label="说明" prop="remark">
          <el-input
            v-model="editForm.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="选填"
            :disabled="editSubmitting"
          />
        </el-form-item>

        <el-form-item label="巡检项">
          <div class="template-items">
            <div
              v-for="(item, index) in editForm.items"
              :key="index"
              class="template-item"
            >
              <div class="template-item__index">{{ index + 1 }}</div>
              <div class="template-item__fields">
                <el-input
                  v-model="item.itemName"
                  maxlength="50"
                  placeholder="巡检项名称（必填，最长 50 字）"
                  :disabled="editSubmitting"
                />
                <el-input
                  v-model="item.standard"
                  maxlength="255"
                  placeholder="检查标准（选填，最长 255 字）"
                  :disabled="editSubmitting"
                />
              </div>
              <div class="template-item__actions">
                <el-button
                  size="small"
                  :icon="Top"
                  :disabled="index === 0 || editSubmitting"
                  @click="moveItem(index, 'up')"
                />
                <el-button
                  size="small"
                  :icon="Bottom"
                  :disabled="index === editForm.items.length - 1 || editSubmitting"
                  @click="moveItem(index, 'down')"
                />
                <el-button
                  size="small"
                  type="danger"
                  :icon="Plus"
                  :disabled="editSubmitting"
                  @click="removeItem(index)"
                >
                  删除
                </el-button>
              </div>
            </div>
            <el-button :icon="Plus" :disabled="editSubmitting" @click="addItem">
              添加巡检项
            </el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="editSubmitting" @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSubmitting" @click="submitEdit">
          {{ editingId ? '保存修改' : '创建模板' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.template-items {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.template-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  background: #fafafa;
}

.template-item__index {
  flex-shrink: 0;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #409eff;
  color: #fff;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-top: 6px;
}

.template-item__fields {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.template-item__actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 4px;
}
</style>
