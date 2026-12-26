/**
 * 管理端枚举与中文标签的统一维护处。
 * 页面与组件只引用这里的映射，不内联判断文案。
 */

/** 管理端 7 个模块键（顺序与后端 AdminModule 一致） */
export const ADMIN_MODULE_KEYS = [
  'MERCHANT_AUDIT',
  'MERCHANT_PROFILE',
  'ANNOUNCEMENT_TASK',
  'INSPECTION',
  'COMPLAINT',
  'USER',
  'AUDIT_LOG',
]

/** 模块键 -> 菜单/页面标题 */
export const ADMIN_MODULE_LABEL = {
  MERCHANT_AUDIT: '商家审核',
  MERCHANT_PROFILE: '商家档案',
  ANNOUNCEMENT_TASK: '公告与任务',
  INSPECTION: '巡检管理',
  COMPLAINT: '投诉处理',
  USER: '用户管理',
  AUDIT_LOG: '审计日志',
}

/** 常用业务错误码（与后端 ErrorCode 对齐） */
export const ERROR_CODES = {
  PARAM_INVALID: 10001,
  UNAUTHORIZED: 10002,
  FORBIDDEN: 10003,
  DUPLICATE_SUBMIT: 10004,
  NOT_FOUND: 10005,
  TOO_FREQUENT: 10006,
  FILE_TYPE_UNSUPPORTED: 10007,
  SYSTEM_BUSY: 10008,
  ACCOUNT_STATUS_ILLEGAL: 20008,
  MERCHANT_STATUS_ILLEGAL: 30008,
  MERCHANT_STATUS_CHANGED: 30009,
  ORDER_NOT_FOUND: 40001,
  ORDER_STATUS_ILLEGAL: 40008,
  COMPLAINT_STATUS_ILLEGAL: 50002,
  TASK_CLOSED: 60001,
  TASK_REVIEW_NOT_ALLOWED: 60005,
  INSPECTION_PLAN_NOT_EXECUTABLE: 60006,
  INSPECTION_RECORD_EXISTS: 60007,
  TASK_SUBMIT_NOT_ALLOWED: 60008,
  MODULE_PERMISSION_DENIED: 70001,
  ADMIN_LOCKED: 70002,
  REASON_REQUIRED: 70003,
  ADMIN_LOGIN_FAILED: 70004,
  ADMIN_DISABLED: 70005,
  CAPTCHA_INVALID: 70006,
  OLD_PASSWORD_INCORRECT: 70007,
  ADMIN_ACCOUNT_OPERATION_ILLEGAL: 70008,
  ADMIN_USERNAME_EXISTS: 70009,
}

/** 管理员账号状态 */
export const ADMIN_STATUS_LABEL = {
  ENABLED: '启用',
  DISABLED: '停用',
}

/** 商家状态 */
export const MERCHANT_STATUS_LABEL = {
  WAIT_AUDIT: '待审核',
  REJECTED: '已驳回',
  RESTING: '休息中',
  OPEN: '营业中',
  PAUSED: '暂停接单',
  DISABLED: '被停用',
}

/** 商家入驻申请状态 */
export const APPLICATION_STATUS_LABEL = {
  WAIT_AUDIT: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}

/** 入驻资料逐项审核结论 */
export const AUDIT_RESULT_LABEL = {
  PASS: '通过',
  REJECT: '不通过',
}

/** 入驻资料分组 */
export const APPLICATION_GROUP_LABEL = {
  SUBJECT: '主体信息',
  BUSINESS: '经营信息',
  QUALIFICATION: '资质材料',
  LOCATION: '位置信息',
}

/** 资质类型 */
export const QUALIFICATION_TYPE_LABEL = {
  ID_CARD_FRONT: '身份证正面',
  ID_CARD_BACK: '身份证反面',
  HEALTH_CERT: '健康证',
  FOOD_LICENSE: '食品经营许可证',
  SMALL_STALL_FILING: '小摊贩备案卡',
}

/** 公告/任务接收范围 */
export const SCOPE_TYPE_LABEL = {
  ALL: '全部商家',
  MERCHANT: '指定商家',
  CATEGORY: '指定品类',
}

/** 公告发布方式 */
export const PUBLISH_TYPE_LABEL = {
  NOW: '立即发布',
  SCHEDULED: '定时发布',
}

/** 公告状态 */
export const ANNOUNCEMENT_STATUS_LABEL = {
  DRAFT: '草稿',
  SCHEDULED: '定时发布',
  PUBLISHED: '已发布',
  WITHDRAWN: '已撤回',
}

/** 任务要求材料类型 */
export const MATERIAL_TYPE_LABEL = {
  TEXT: '文字说明',
  IMAGE: '图片',
  FILE: '附件',
}

/** 任务状态 */
export const TASK_STATUS_LABEL = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  CLOSED: '已关闭',
}

/** 任务接收状态 */
export const TASK_RECEIVER_STATUS_LABEL = {
  WAIT_SUBMIT: '待提交',
  SUBMITTED: '已提交',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}

/** 任务提交审核 / 整改复核结果 */
export const REVIEW_RESULT_LABEL = {
  PASS: '通过',
  REJECT: '驳回',
}

/** 巡检计划状态 */
export const INSPECTION_PLAN_STATUS_LABEL = {
  WAIT_EXEC: '待执行',
  RECTIFYING: '整改中',
  CLOSED: '已闭环',
}

/** 巡检项结论 */
export const INSPECTION_ITEM_RESULT_LABEL = {
  PASS: '通过',
  FAIL: '不通过',
  NA: '不适用',
}

/** 巡检记录总体结论 */
export const INSPECTION_RECORD_RESULT_LABEL = {
  PASS: '通过',
  FAIL: '不通过',
}

/** 整改任务状态 */
export const RECTIFICATION_STATUS_LABEL = {
  WAIT_SUBMIT: '待提交',
  WAIT_REVIEW: '待复核',
  CLOSED: '已关闭',
}

/** 巡检模板状态 */
export const INSPECTION_TEMPLATE_STATUS_LABEL = {
  ENABLED: '启用',
  DISABLED: '停用',
}

/** 巡检计划通知标志（notified 为 0/1 整数） */
export const INSPECTION_PLAN_NOTIFIED_LABEL = {
  0: '未通知',
  1: '已通知',
}

/** 商家资质状态 */
export const QUALIFICATION_STATUS_LABEL = {
  VALID: '有效',
  EXPIRED: '已过期',
}

/** 商家定位变更来源 */
export const LOCATION_SOURCE_LABEL = {
  SELF: '商家自主更新',
  ADMIN: '管理员修正',
}

/** 商家信息变更记录的操作方 */
export const MERCHANT_CHANGE_OPERATOR_LABEL = {
  MERCHANT: '商家',
  ADMIN: '管理员',
}

/** 用户性别 */
export const GENDER_LABEL = {
  UNKNOWN: '保密',
  MALE: '男',
  FEMALE: '女',
}

/** 整改任务来源 */
export const RECTIFICATION_SOURCE_LABEL = {
  INSPECTION: '巡检',
  COMPLAINT: '投诉',
  WARNING: '警告',
}

/** 投诉状态 */
export const COMPLAINT_STATUS_LABEL = {
  WAIT_ACCEPT: '待受理',
  PROCESSING: '处理中',
  WAIT_CONFIRM: '待用户确认',
  CLOSED: '已关闭',
}

/** 投诉类型 */
export const COMPLAINT_TYPE_LABEL = {
  FOOD_QUALITY: '餐品质量',
  MISSING_ITEM: '缺料漏菜',
  SERVICE: '商家服务',
  FAKE_LOCATION: '虚假位置',
  HYGIENE: '卫生问题',
  OTHER: '其他',
}

/** 投诉来源 */
export const COMPLAINT_SOURCE_LABEL = {
  ORDER: '订单详情入口',
  MERCHANT: '商家详情入口',
  FEEDBACK: '意见反馈入口',
}

/** 投诉责任认定 */
export const COMPLAINT_RESPONSIBILITY_LABEL = {
  MERCHANT: '商家责任',
  USER: '用户责任',
  BOTH: '双方责任',
  UNKNOWN: '无法认定',
}

/** 投诉处理措施 */
export const COMPLAINT_MEASURE_LABEL = {
  NONE: '无责',
  WARNING: '警告',
  RECTIFY: '整改',
  DISABLE: '停用',
}

/** 投诉关闭方式 */
export const COMPLAINT_CLOSE_TYPE_LABEL = {
  USER_CONFIRM: '用户确认',
  AUTO_CLOSE: '自动关闭',
  USER_WITHDRAW: '用户撤回',
  ADMIN_CLOSE: '管理员关闭',
}

/** 投诉处理流水操作方 */
export const COMPLAINT_OPERATOR_TYPE_LABEL = {
  ADMIN: '管理员',
  USER: '用户',
  MERCHANT: '商家',
  SYSTEM: '系统',
}

/** 投诉处理流水动作 */
export const COMPLAINT_ACTION_LABEL = {
  SUBMIT: '提交',
  ACCEPT: '受理',
  HANDLE: '处理',
  RESULT: '处理结果',
  USER_CONFIRM: '用户确认',
  USER_REOPEN: '用户重开',
  USER_WITHDRAW: '用户撤回',
  MERCHANT_APPEAL: '商家申诉',
  APPEAL_REVIEW: '申诉复核',
  AUTO_CLOSE: '自动关闭',
}

/** 用户账号状态 */
export const ACCOUNT_STATUS_LABEL = {
  NORMAL: '正常',
  BANNED: '已封禁',
  CLOSED: '已注销',
}

/** 订单状态（后端 OrderStatus） */
export const ORDER_STATUS_LABEL = {
  PENDING: '待接单',
  MAKING: '制作中',
  SHORTAGE_WAIT: '缺料待确认',
  WAIT_PICKUP: '待取餐',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}

/** 订单类型（后端 OrderConstants） */
export const ORDER_TYPE_LABEL = {
  ONLINE: '线上单',
  INSTORE: '到店扫码单',
}

/** 订单取消类型 */
export const ORDER_CANCEL_TYPE_LABEL = {
  USER_CANCEL: '用户取消',
  MERCHANT_REJECT: '商家拒单',
  TIMEOUT_UNACCEPTED: '待接单超时取消',
  MERCHANT_AGREE: '商家同意取消',
  SHORTAGE_USER_CANCEL: '缺料时用户取消',
  SHORTAGE_TIMEOUT: '缺料确认超时取消',
}

/** 订单取消申请状态 */
export const ORDER_CANCEL_APPLY_STATUS_LABEL = {
  NONE: '无取消申请',
  PENDING: '待商家处理',
  AGREED: '商家已同意',
  REFUSED: '商家已拒绝',
}

/** 订单明细状态 */
export const ORDER_ITEM_STATUS_LABEL = {
  NORMAL: '正常',
  REPLACED: '已替换',
  REMOVED: '已移除',
}

/** 缺料处理状态 */
export const ORDER_SHORTAGE_STATUS_LABEL = {
  WAIT_USER: '待用户确认',
  ACCEPTED: '用户已接受',
  CANCELLED: '已取消',
  TIMEOUT: '已超时',
}

/** 缺料处理方式 */
export const ORDER_SHORTAGE_HANDLE_TYPE_LABEL = {
  REPLACE: '替换',
  REMOVE: '减项',
  SUGGEST_CANCEL: '建议取消',
}

/** 缺料时用户选择 */
export const ORDER_SHORTAGE_CHOICE_LABEL = {
  ACCEPT: '接受处理',
  CANCEL: '取消订单',
  CHANGE_PRODUCT: '更换菜品',
}

/** 订单操作方 */
export const ORDER_OPERATOR_TYPE_LABEL = {
  USER: '用户',
  MERCHANT: '商家',
  SYSTEM: '系统',
}

/** 订单操作日志动作 */
export const ORDER_LOG_ACTION_LABEL = {
  CREATE: '创建订单',
  ACCEPT: '商家接单',
  REJECT: '商家拒单',
  MAKE_DONE: '制作完成',
  PICKUP: '确认取餐',
  CANCEL_APPLY: '申请取消',
  CANCEL_AGREE: '同意取消',
  CANCEL_REFUSE: '拒绝取消',
  USER_CANCEL: '用户取消',
  SHORTAGE_INIT: '发起缺料',
  SHORTAGE_CONFIRM: '确认缺料处理',
  SHORTAGE_CANCEL: '缺料取消订单',
  TIMEOUT_CANCEL: '超时取消',
  AUTO_COMPLETE: '自动完成',
}

/** 审计日志结果 */
export const AUDIT_LOG_RESULT_LABEL = {
  SUCCESS: '成功',
  FAIL: '失败',
}

/** 审计日志操作方 */
export const AUDIT_OPERATOR_ROLE_LABEL = {
  ADMIN: '管理员',
  USER: '用户',
  MERCHANT: '商家',
  SYSTEM: '系统',
  ANONYMOUS: '匿名登录',
}

/** 审计日志模块 */
export const AUDIT_MODULE_LABEL = {
  AUTH: '认证',
  ADMIN_ACCOUNT: '管理员账号',
  MERCHANT_AUDIT: '商家审核',
  MERCHANT_PROFILE: '商家档案',
  ANNOUNCEMENT_TASK: '公告与任务',
  INSPECTION: '巡检管理',
  COMPLAINT: '投诉处理',
  USER: '用户管理',
  AUDIT_LOG: '审计日志',
}

/** 审计日志对象类型 */
export const AUDIT_OBJECT_TYPE_LABEL = {
  MERCHANT: '商家',
  ADMIN: '管理员',
  ANNOUNCEMENT: '公告',
  TASK: '任务',
  INSPECTION: '巡检',
  COMPLAINT: '投诉',
  USER: '用户',
  PHONE: '手机号',
  AUDIT_LOG: '审计日志',
}

/** 审计动作 */
export const AUDIT_ACTION_LABEL = {
  AUDIT: '审核',
  STOP: '停用',
  RESUME: '恢复',
  UPDATE: '修改',
  CREATE: '新增',
  PUBLISH: '发布',
  WITHDRAW: '撤回',
  HANDLE: '处理',
  VIEW: '查看',
  DELETE: '注销',
  EXPORT: '导出',
  LOGIN: '登录',
  LOGOUT: '登出',
  CHANGE_PASSWORD: '修改密码',
  RESET_PASSWORD: '重置密码',
}

/** 字典类型 */
export const DICT_TYPE_LABEL = {
  MERCHANT_CATEGORY: '主营品类',
  BUSINESS_AREA: '经营区域',
}

/** Element Plus Tag 颜色映射（按枚举值取颜色） */
export const MERCHANT_STATUS_TAG_TYPE = {
  WAIT_AUDIT: 'warning',
  REJECTED: 'danger',
  RESTING: 'info',
  OPEN: 'success',
  PAUSED: 'warning',
  DISABLED: 'danger',
}

export const ADMIN_STATUS_TAG_TYPE = {
  ENABLED: 'success',
  DISABLED: 'info',
}

export const ANNOUNCEMENT_STATUS_TAG_TYPE = {
  DRAFT: 'info',
  SCHEDULED: 'warning',
  PUBLISHED: 'success',
  WITHDRAWN: 'info',
}

export const TASK_STATUS_TAG_TYPE = {
  DRAFT: 'info',
  PUBLISHED: 'success',
  CLOSED: 'info',
}

export const TASK_RECEIVER_STATUS_TAG_TYPE = {
  WAIT_SUBMIT: 'warning',
  SUBMITTED: 'primary',
  APPROVED: 'success',
  REJECTED: 'danger',
}

export const INSPECTION_ITEM_RESULT_TAG_TYPE = {
  PASS: 'success',
  FAIL: 'danger',
  NA: 'info',
}

export const APPLICATION_STATUS_TAG_TYPE = {
  WAIT_AUDIT: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
}

export const AUDIT_RESULT_TAG_TYPE = {
  PASS: 'success',
  REJECT: 'danger',
}

export const ACCOUNT_STATUS_TAG_TYPE = {
  NORMAL: 'success',
  BANNED: 'danger',
  CLOSED: 'info',
}

export const COMPLAINT_STATUS_TAG_TYPE = {
  WAIT_ACCEPT: 'warning',
  PROCESSING: 'primary',
  WAIT_CONFIRM: 'warning',
  CLOSED: 'success',
}

export const AUDIT_LOG_RESULT_TAG_TYPE = {
  SUCCESS: 'success',
  FAIL: 'danger',
}

export const INSPECTION_TEMPLATE_STATUS_TAG_TYPE = {
  ENABLED: 'success',
  DISABLED: 'info',
}

export const INSPECTION_PLAN_STATUS_TAG_TYPE = {
  WAIT_EXEC: 'warning',
  RECTIFYING: 'warning',
  CLOSED: 'success',
}

export const INSPECTION_RECORD_RESULT_TAG_TYPE = {
  PASS: 'success',
  FAIL: 'danger',
}

export const RECTIFICATION_STATUS_TAG_TYPE = {
  WAIT_SUBMIT: 'warning',
  WAIT_REVIEW: 'primary',
  CLOSED: 'success',
}

export const REVIEW_RESULT_TAG_TYPE = {
  PASS: 'success',
  REJECT: 'danger',
}

export const QUALIFICATION_STATUS_TAG_TYPE = {
  VALID: 'success',
  EXPIRED: 'danger',
}

/** 把 { VALUE: '标签' } 映射转换为 el-select 选项数组 */
export function toSelectOptions(labelMap) {
  return Object.entries(labelMap || {}).map(([value, label]) => ({ value, label }))
}
