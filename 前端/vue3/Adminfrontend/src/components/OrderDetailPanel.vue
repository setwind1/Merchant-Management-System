<script setup>
import { computed } from 'vue'
import StatusTag from '@/components/StatusTag.vue'
import EmptyState from '@/components/EmptyState.vue'
import {
  ORDER_CANCEL_APPLY_STATUS_LABEL,
  ORDER_CANCEL_TYPE_LABEL,
  ORDER_ITEM_STATUS_LABEL,
  ORDER_LOG_ACTION_LABEL,
  ORDER_OPERATOR_TYPE_LABEL,
  ORDER_SHORTAGE_CHOICE_LABEL,
  ORDER_SHORTAGE_HANDLE_TYPE_LABEL,
  ORDER_SHORTAGE_STATUS_LABEL,
  ORDER_STATUS_LABEL,
  ORDER_TYPE_LABEL,
} from '@/constants/enums'
import { displayText, formatDateTime } from '@/utils/format'

const props = defineProps({
  order: { type: Object, required: true },
})

const items = computed(() => props.order.items || [])
const logs = computed(() => props.order.operationLogs || [])
const shortage = computed(() => props.order.shortage || null)
</script>

<template>
  <div class="order-detail admin-stack">
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="订单号">{{ displayText(order.orderNo) }}</el-descriptions-item>
      <el-descriptions-item label="订单状态">
        <StatusTag :value="order.status" :map="ORDER_STATUS_LABEL" />
      </el-descriptions-item>
      <el-descriptions-item label="订单类型">
        {{ ORDER_TYPE_LABEL[order.orderType] || displayText(order.orderType) }}
      </el-descriptions-item>
      <el-descriptions-item label="取餐号">{{ displayText(order.pickupNo) }}</el-descriptions-item>
      <el-descriptions-item label="订单金额">
        {{ order.totalAmount === null || order.totalAmount === undefined ? '—' : `¥${order.totalAmount}` }}
      </el-descriptions-item>
      <el-descriptions-item label="商品件数">{{ displayText(order.itemCount) }}</el-descriptions-item>
      <el-descriptions-item label="下单时间">{{ formatDateTime(order.createTime) }}</el-descriptions-item>
      <el-descriptions-item label="接单时间">{{ formatDateTime(order.acceptTime) }}</el-descriptions-item>
      <el-descriptions-item label="制作完成时间">{{ formatDateTime(order.makeDoneTime) }}</el-descriptions-item>
      <el-descriptions-item label="取餐时间">{{ formatDateTime(order.pickupTime) }}</el-descriptions-item>
      <el-descriptions-item label="取消时间">{{ formatDateTime(order.cancelTime) }}</el-descriptions-item>
      <el-descriptions-item label="取消类型">
        {{ order.cancelType ? (ORDER_CANCEL_TYPE_LABEL[order.cancelType] || order.cancelType) : '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="取消原因" :span="2">{{ displayText(order.cancelReason) }}</el-descriptions-item>
      <el-descriptions-item label="取消申请状态">
        {{ order.cancelApplyStatus ? (ORDER_CANCEL_APPLY_STATUS_LABEL[order.cancelApplyStatus] || order.cancelApplyStatus) : '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="取消申请原因">{{ displayText(order.cancelApplyReason) }}</el-descriptions-item>
      <el-descriptions-item label="商家拒绝原因" :span="2">{{ displayText(order.cancelRefuseReason) }}</el-descriptions-item>
      <el-descriptions-item label="订单备注" :span="2">{{ displayText(order.remark) }}</el-descriptions-item>
      <el-descriptions-item label="商家 ID">
        <span class="admin-mono">{{ displayText(order.merchantId) }}</span>
      </el-descriptions-item>
      <el-descriptions-item label="用户账号 ID">
        <span class="admin-mono">{{ displayText(order.accountId) }}</span>
      </el-descriptions-item>
    </el-descriptions>

    <div>
      <div class="admin-section-title">订单明细</div>
      <EmptyState v-if="items.length === 0" description="无订单明细" />
      <el-table v-else :data="items" border size="small">
        <el-table-column prop="productName" label="商品" min-width="140" show-overflow-tooltip />
        <el-table-column label="单价" width="90">
          <template #default="{ row }">¥{{ row.unitAmount }}</template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="70" align="center" />
        <el-table-column label="小计" width="90">
          <template #default="{ row }">¥{{ row.itemAmount }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            {{ ORDER_ITEM_STATUS_LABEL[row.status] || displayText(row.status) }}
          </template>
        </el-table-column>
        <el-table-column label="选项" min-width="200">
          <template #default="{ row }">
            <span v-if="!row.options || row.options.length === 0" class="admin-text-muted">—</span>
            <div v-for="opt in row.options || []" :key="opt.id" class="order-detail__option">
              {{ opt.groupName }}：{{ opt.optionName }}
              <span v-if="Number(opt.addPrice) > 0" class="admin-text-muted">（+¥{{ opt.addPrice }}）</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ displayText(row.remark) }}</template>
        </el-table-column>
      </el-table>
    </div>

    <div v-if="shortage">
      <div class="admin-section-title">缺料处理</div>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="处理状态">
          {{ ORDER_SHORTAGE_STATUS_LABEL[shortage.status] || displayText(shortage.status) }}
        </el-descriptions-item>
        <el-descriptions-item label="过期时间">{{ formatDateTime(shortage.expireTime) }}</el-descriptions-item>
        <el-descriptions-item label="用户选择">
          {{ shortage.userChoice ? (ORDER_SHORTAGE_CHOICE_LABEL[shortage.userChoice] || shortage.userChoice) : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="金额变化">
          {{ displayText(shortage.beforeAmount) }} → {{ displayText(shortage.afterAmount) }}
        </el-descriptions-item>
      </el-descriptions>
      <el-table v-if="shortage.items && shortage.items.length" :data="shortage.items" border size="small" style="margin-top: 12px">
        <el-table-column prop="groupName" label="选项组" width="120" />
        <el-table-column prop="optionName" label="缺料选项" min-width="140" />
        <el-table-column label="处理方式" width="110">
          <template #default="{ row }">
            {{ ORDER_SHORTAGE_HANDLE_TYPE_LABEL[row.handleType] || displayText(row.handleType) }}
          </template>
        </el-table-column>
        <el-table-column label="替换选项" min-width="140">
          <template #default="{ row }">{{ displayText(row.replaceOptionName) }}</template>
        </el-table-column>
      </el-table>
    </div>

    <div>
      <div class="admin-section-title">操作日志</div>
      <EmptyState v-if="logs.length === 0" description="无操作日志" />
      <el-timeline v-else>
        <el-timeline-item
          v-for="(log, index) in logs"
          :key="index"
          :timestamp="formatDateTime(log.createTime)"
          placement="top"
        >
          <div>
            <strong>{{ ORDER_LOG_ACTION_LABEL[log.action] || displayText(log.action) }}</strong>
            <span class="admin-text-muted">
              · {{ ORDER_OPERATOR_TYPE_LABEL[log.operatorType] || displayText(log.operatorType) }}
            </span>
          </div>
          <div v-if="log.fromStatus || log.toStatus" class="admin-text-muted" style="font-size: 12px; margin-top: 4px">
            {{ displayText(log.fromStatus) }} → {{ displayText(log.toStatus) }}
          </div>
          <div v-if="log.remark" style="margin-top: 4px">{{ log.remark }}</div>
        </el-timeline-item>
      </el-timeline>
    </div>
  </div>
</template>

<style scoped>
.order-detail__option {
  line-height: 1.6;
  font-size: 13px;
}
</style>
