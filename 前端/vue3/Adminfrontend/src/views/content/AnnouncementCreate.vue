<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import ScopeSelector from '@/components/ScopeSelector.vue'
import { publishAnnouncement } from '@/api/content'
import { PUBLISH_TYPE_LABEL } from '@/constants/enums'
import { todayDateString } from '@/utils/date'

const router = useRouter()
const formRef = ref(null)
const submitting = ref(false)
const submitError = ref('')

const form = reactive({
  title: '',
  content: '',
  scopeType: 'ALL',
  scopeValue: [],
  needReceipt: true,
  publishType: 'NOW',
  publishTime: '',
  expireTime: '',
})

const publishTypeOptions = Object.entries(PUBLISH_TYPE_LABEL).map(([value, label]) => ({ value, label }))

const isScheduled = computed(() => form.publishType === 'SCHEDULED')
const nowText = () => {
  const date = new Date()
  const pad = (value) => String(value).padStart(2, '0')
  return `${todayDateString(date)} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function validatePublishTime(rule, value, callback) {
  if (!isScheduled.value) {
    callback()
    return
  }
  if (!value) {
    callback(new Error('定时发布必须填写发布时间'))
    return
  }
  if (new Date(value.replace(' ', 'T')).getTime() <= Date.now()) {
    callback(new Error('定时发布时间必须晚于当前时间'))
    return
  }
  callback()
}

function validateExpireTime(rule, value, callback) {
  if (!value) {
    callback()
    return
  }
  const base = isScheduled.value ? form.publishTime : nowText()
  if (!base) {
    callback()
    return
  }
  if (new Date(value.replace(' ', 'T')).getTime() <= new Date(base.replace(' ', 'T')).getTime()) {
    callback(new Error(isScheduled.value ? '过期时间必须晚于定时发布时间' : '过期时间必须晚于当前时间'))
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
    { required: true, message: '请输入公告标题', trigger: 'blur' },
    { max: 100, message: '标题最长 100 字', trigger: 'blur' },
  ],
  content: [{ required: true, message: '请输入公告正文', trigger: 'blur' }],
  publishTime: [{ validator: validatePublishTime, trigger: 'change' }],
  expireTime: [{ validator: validateExpireTime, trigger: 'change' }],
  scopeValue: [{ validator: validateScope, trigger: 'change' }],
}

function handlePublishTypeChange() {
  if (!isScheduled.value) {
    form.publishTime = ''
  }
  formRef.value?.clearValidate(['publishTime', 'expireTime'])
}

async function submit() {
  if (submitting.value) return
  submitError.value = ''

  const valid = await formRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return

  const payload = {
    title: form.title.trim(),
    content: form.content,
    scopeType: form.scopeType,
    scopeValue: form.scopeType === 'ALL' ? [] : [...form.scopeValue],
    needReceipt: form.needReceipt,
    publishType: form.publishType,
    publishTime: isScheduled.value ? form.publishTime : undefined,
    expireTime: form.expireTime || undefined,
  }

  submitting.value = true
  try {
    const id = await publishAnnouncement(payload, { silentError: true })
    ElMessage.success('公告发布成功')
    if (id !== null && id !== undefined) {
      await router.push(`/content/announcements/${encodeURIComponent(id)}`)
    } else {
      await router.push('/content/announcements')
    }
  } catch (err) {
    submitError.value = err?.message || '发布失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

function goBack() {
  router.push('/content/announcements')
}
</script>

<template>
  <div class="admin-page">
    <PageHeader title="发布公告" subtitle="发布范围、定时时间与过期时间均按后端校验规则填写">
      <el-button @click="goBack">返回公告列表</el-button>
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
        <el-form-item label="公告标题" prop="title">
          <el-input
            v-model="form.title"
            maxlength="100"
            show-word-limit
            placeholder="请输入公告标题（最长 100 字）"
            :disabled="submitting"
          />
        </el-form-item>

        <el-form-item label="公告正文" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="10"
            placeholder="请输入公告正文，支持换行"
            :disabled="submitting"
          />
          <div class="announcement-tip">正文按纯文本保存与展示，不支持 HTML 富文本。</div>
        </el-form-item>

        <ScopeSelector
          v-model:scope-type="form.scopeType"
          v-model:scope-value="form.scopeValue"
          :disabled="submitting"
        />

        <el-form-item label="已读回执">
          <el-switch v-model="form.needReceipt" :disabled="submitting" />
          <span class="announcement-tip announcement-tip--inline">
            {{ form.needReceipt ? '需要商家回执，发布后可查看已读/未读名单' : '不需要回执，发布后不统计已读/未读' }}
          </span>
        </el-form-item>

        <el-form-item label="发布时间" prop="publishType">
          <el-radio-group
            v-model="form.publishType"
            :disabled="submitting"
            @change="handlePublishTypeChange"
          >
            <el-radio v-for="item in publishTypeOptions" :key="item.value" :value="item.value">
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="isScheduled" label="定时时间" prop="publishTime">
          <el-date-picker
            v-model="form.publishTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择定时发布时间"
            :disabled="submitting"
            style="width: 260px"
          />
          <span class="announcement-tip announcement-tip--inline">必须晚于当前时间</span>
        </el-form-item>

        <el-form-item label="过期时间" prop="expireTime">
          <el-date-picker
            v-model="form.expireTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            placeholder="可选，过期后商家端不再展示"
            clearable
            :disabled="submitting"
            style="width: 260px"
          />
          <span class="announcement-tip announcement-tip--inline">
            必须晚于{{ isScheduled ? '定时发布时间' : '当前时间' }}
          </span>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">发布公告</el-button>
          <el-button :disabled="submitting" @click="goBack">取消</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<style scoped>
.announcement-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-top: 4px;
}

.announcement-tip--inline {
  margin: 0 0 0 12px;
}
</style>
