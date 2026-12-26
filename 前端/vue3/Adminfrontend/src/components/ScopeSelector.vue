<script setup>
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'
import { SCOPE_TYPE_LABEL, toSelectOptions } from '@/constants/enums'
import MerchantSelect from '@/components/MerchantSelect.vue'

/**
 * 公告 / 任务的接收范围选择。
 * scopeType: ALL / MERCHANT / CATEGORY
 * scopeValue: MERCHANT 时商家 ID 字符串数组；CATEGORY 时品类编码数组；ALL 时为空数组
 */
const props = defineProps({
  scopeType: { type: String, default: 'ALL' },
  scopeValue: { type: Array, default: () => [] },
  disabled: { type: Boolean, default: false },
})

const emit = defineEmits(['update:scopeType', 'update:scopeValue'])

const auth = useAuthStore()
const dict = useDictStore()

const canPickMerchants = computed(() => auth.hasModule('MERCHANT_PROFILE'))
const scopeOptions = computed(() =>
  toSelectOptions(SCOPE_TYPE_LABEL).map((item) => ({
    ...item,
    disabled: item.value === 'MERCHANT' && !canPickMerchants.value,
  })),
)
const categoryOptions = computed(() => dict.options('MERCHANT_CATEGORY'))

dict.ensure('MERCHANT_CATEGORY').catch(() => {})

function handleScopeType(value) {
  emit('update:scopeType', value)
  emit('update:scopeValue', [])
}
</script>

<template>
  <div class="scope-selector">
    <el-form-item label="接收范围">
      <el-radio-group
        :model-value="scopeType"
        :disabled="disabled"
        @update:model-value="handleScopeType"
      >
        <el-radio
          v-for="item in scopeOptions"
          :key="item.value"
          :value="item.value"
          :disabled="item.disabled"
        >
          {{ item.label }}
        </el-radio>
      </el-radio-group>
    </el-form-item>

    <el-form-item v-if="scopeType === 'CATEGORY'" label="选择品类">
      <el-select
        :model-value="scopeValue"
        multiple
        filterable
        placeholder="选择一个或多个主营品类"
        :disabled="disabled"
        style="width: 420px"
        @update:model-value="emit('update:scopeValue', $event || [])"
      >
        <el-option
          v-for="item in categoryOptions"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
    </el-form-item>

    <el-form-item v-if="scopeType === 'MERCHANT'" label="选择商家">
      <MerchantSelect
        :model-value="scopeValue"
        :disabled="disabled || !canPickMerchants"
        @update:model-value="emit('update:scopeValue', $event)"
      />
      <div v-if="!canPickMerchants" class="scope-selector__tip">
        当前账号没有「商家档案」模块权限，无法调用商家列表接口；请改用「全部商家」或「指定品类」，或联系超级管理员补充模块权限。
      </div>
    </el-form-item>

    <div v-if="scopeType === 'ALL'" class="scope-selector__tip scope-selector__tip--inline">
      接收者按发布时的全部商家生成；后续新入驻的商家不会收到本条。
    </div>
  </div>
</template>

<style scoped>
.scope-selector__tip {
  width: 100%;
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.5;
  color: #e6a23c;
}

.scope-selector__tip--inline {
  margin: 0 0 16px 120px;
  color: #909399;
}
</style>
