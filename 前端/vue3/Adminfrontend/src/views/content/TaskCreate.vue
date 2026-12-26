<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import ScopeSelector from '@/components/ScopeSelector.vue'
import { publishTask } from '@/api/content'
import { MATERIAL_TYPE_LABEL } from '@/constants/enums'

const router = useRouter()
const formRef = ref(null)
const submitting = ref(false)
const submitError = ref('')

const materialOptions = Object.entries(MATERIAL_TYPE_LABEL).map(([value, label]) => ({
  value,
  label,
}))

const form = reactive({
  title: '',
  requirement: '',
  materialType: [],
  scopeType: 'ALL',
  scopeValue: [],
  deadline: '',
})

const materialText = computed(() =>
  form.materialType.map((value) => MATERIAL_TYPE_LABEL[value] || value).join('、'),
)

function validateMaterial(rule, value, callback) {
  if (!Array.isArray(value) || value.length === 0) {
    callback(new Error('请至少选择一种材料类型'))
    return
  }
  callback()
}

function validateDeadline(rule, value, callback) {
  if (!value) {
    callback(new Error('请选择截止时间'))
    return
  }
  if (new Date(value.replace(' ', 'T')).getTime() <= Date.now()) {
    callback(new Error('截止时间必须晚于当前时间'))
    return
  }
  callback()
}

function validateScope(rule, value, callback) {
  if (form.scopeType === 'ALL') {
    callback()
    return
  }
  if (!Array.isArray(form.scopeValue) || form.scopeValue.length === 0) {
    callback(new Error(form.scopeType === 'MERCHANT' ? '请选择接收商家' : '请选择接收品类'))
    return
  }
  callback()
}

const rules = {
  title: [
    { required: true, message: '请输入任务标题', trigger: 'blur' },
    { max: 100, message: '标题最长 100 字', trigger: 'blur' },
  ],
  requirement: [{ required: true, message: '请输入要求说明', trigger: 'blur' }],
  materialType: [{ validator: validateMaterial, trigger: 'change' }],
  deadline: [{ validator: validateDeadline, trigger: 'change' }],
  scopeValue: [{ validator: validateScope, trigger: 'change' }],
}

async function submit() {
  if (submitting.value) return
  submitError.value = ''

  const valid = await formRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  // 后端按逗号分隔存储材料类型；前端过滤空项并去重，避免尾随逗号
  const types = [...new Set(form.materialType.filter(Boolean))]

  const payload = {
    title: form.title.trim(),
    requirement: form.requirement,
    materialType: types.join(','),
    scopeType: form.scopeType,
    scopeValue: form.scopeType === 'ALL' ? [] : [...form.scopeValue],
    deadline: form.deadline,
  }

  submitting.value = true
  try {
    const id = await publishTask(payload, { silentError: true })
    ElMessage.success('任务已下发')
    if (id !== null && id !== undefined) {
      await router.push(`/content/tasks/${encodeURIComponent(id)}`)
    } else {
      await router.push('/content/tasks')
    }
  } catch (err) {
    submitError.value = err?.message || '下发失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

function goBack() {
  router.push('/content/tasks')
}
</script>

<template>
  <div class="admin-page">
    <PageHeader title="下发任务" subtitle="任务下发后立即生效；商家需在截止时间前按材料要求提交">
      <el-button @click="goBack">返回任务列表</el-button>
    </PageHeader>

    <div class="admin-card">
      <el-alert
        v-if="submitError"
        type="error"
        :title="submitError"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      />

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="120px"
        style="max-width: 760px"
        @submit.prevent="submit"
      >
        <el-form-item label="任务标题" prop="title">
          <el-input
            v-model="form.title"
            maxlength="100"
            show-word-limit
            placeholder="请输入任务标题（最长 100 字）"
            :disabled="submitting"
          />
        </el-form-item>

        <el-form-item label="要求说明" prop="requirement">
          <el-input
            v-model="form.requirement"
            type="textarea"
            :rows="6"
            placeholder="请说明需要商家完成的事项与标准"
            :disabled="submitting"
          />
        </el-form-item>

        <el-form-item label="材料要求" prop="materialType">
          <el-checkbox-group v-model="form.materialType" :disabled="submitting">
            <el-checkbox
              v-for="item in materialOptions"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-checkbox>
          </el-checkbox-group>
          <div class="task-tip">
            已选：{{ materialText || '未选择' }}（多个类型提交时以英文逗号拼接）
          </div>
        </el-form-item>

        <ScopeSelector
          v-model:scope-type="form.scopeType"
          v-model:scope-value="form.scopeValue"
          :disabled="submitting"
        />

        <el-form-item label="截止时间" prop="deadline">
          <el-date-picker
            v-model="form.deadline"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择截止时间"
            :disabled="submitting"
            style="width: 260px"
          />
          <span class="task-tip task-tip--inline">必须晚于当前时间</span>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">下发任务</el-button>
          <el-button :disabled="submitting" @click="goBack">取消</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<style scoped>
.task-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-top: 4px;
}

.task-tip--inline {
  margin: 0 0 0 12px;
}
</style>
