import AdminLayout from '@/layouts/AdminLayout.vue'

/**
 * 路由表是菜单的唯一数据源（AdminLayout 按 meta.module / superAdminOnly 过滤）。
 * - meta.public：无需登录即可访问；
 * - meta.module：访问所需模块键（与登录响应 modules 对齐）；
 * - meta.superAdminOnly：仅超级管理员；
 * - meta.hidden：不在侧边栏菜单展示（详情/表单页使用，并配合 activeMenu 高亮所属列表菜单）；
 * - meta.activeMenu：隐藏页面应高亮的菜单路径；
 * - meta.menuGroup：收进侧边栏分组（分组配置见 constants/menu.js）；
 * - meta.icon：Element Plus 图标名。
 */
export const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { title: '管理员登录', public: true },
  },
  {
    path: '/',
    component: AdminLayout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/DashboardView.vue'),
        meta: { title: '首页', icon: 'HomeFilled' },
      },
      {
        path: 'merchant-audit',
        name: 'MerchantAudit',
        component: () => import('@/views/merchant-audit/PendingList.vue'),
        meta: { title: '商家审核', module: 'MERCHANT_AUDIT', icon: 'DocumentChecked' },
      },
      {
        path: 'merchant-audit/:applicationId',
        name: 'MerchantAuditDetail',
        component: () => import('@/views/merchant-audit/AuditDetail.vue'),
        meta: {
          title: '商家审核详情',
          module: 'MERCHANT_AUDIT',
          hidden: true,
          activeMenu: '/merchant-audit',
        },
      },
      {
        path: 'merchants',
        name: 'Merchants',
        component: () => import('@/views/merchant/ProfileList.vue'),
        meta: { title: '商家档案', module: 'MERCHANT_PROFILE', icon: 'Shop' },
      },
      {
        path: 'merchants/:id',
        name: 'MerchantDetail',
        component: () => import('@/views/merchant/ProfileDetail.vue'),
        meta: {
          title: '商家详情',
          module: 'MERCHANT_PROFILE',
          hidden: true,
          activeMenu: '/merchants',
        },
      },
      {
        path: 'content/announcements',
        name: 'Announcements',
        component: () => import('@/views/content/AnnouncementList.vue'),
        meta: {
          title: '公告管理',
          module: 'ANNOUNCEMENT_TASK',
          menuGroup: 'CONTENT',
        },
      },
      {
        path: 'content/announcements/new',
        name: 'AnnouncementCreate',
        component: () => import('@/views/content/AnnouncementCreate.vue'),
        meta: {
          title: '发布公告',
          module: 'ANNOUNCEMENT_TASK',
          hidden: true,
          activeMenu: '/content/announcements',
        },
      },
      {
        path: 'content/announcements/:id',
        name: 'AnnouncementDetail',
        component: () => import('@/views/content/AnnouncementDetail.vue'),
        meta: {
          title: '公告详情',
          module: 'ANNOUNCEMENT_TASK',
          hidden: true,
          activeMenu: '/content/announcements',
        },
      },
      {
        path: 'content/tasks',
        name: 'Tasks',
        component: () => import('@/views/content/TaskList.vue'),
        meta: {
          title: '任务管理',
          module: 'ANNOUNCEMENT_TASK',
          menuGroup: 'CONTENT',
        },
      },
      {
        path: 'content/tasks/new',
        name: 'TaskCreate',
        component: () => import('@/views/content/TaskCreate.vue'),
        meta: {
          title: '下发任务',
          module: 'ANNOUNCEMENT_TASK',
          hidden: true,
          activeMenu: '/content/tasks',
        },
      },
      {
        path: 'content/tasks/:taskId/receivers',
        name: 'TaskReceivers',
        component: () => import('@/views/content/TaskReceivers.vue'),
        meta: {
          title: '任务接收情况',
          module: 'ANNOUNCEMENT_TASK',
          hidden: true,
          activeMenu: '/content/tasks',
        },
      },
      {
        path: 'content/tasks/:taskId/receivers/:receiverId',
        name: 'TaskReceiverDetail',
        component: () => import('@/views/content/TaskReceiverDetail.vue'),
        meta: {
          title: '任务提交审核',
          module: 'ANNOUNCEMENT_TASK',
          hidden: true,
          activeMenu: '/content/tasks',
        },
      },
      {
        path: 'content/tasks/:taskId',
        name: 'TaskDetail',
        component: () => import('@/views/content/TaskDetail.vue'),
        meta: {
          title: '任务详情',
          module: 'ANNOUNCEMENT_TASK',
          hidden: true,
          activeMenu: '/content/tasks',
        },
      },
      {
        path: 'inspection/templates',
        name: 'InspectionTemplates',
        component: () => import('@/views/inspection/TemplateList.vue'),
        meta: {
          title: '巡检模板',
          module: 'INSPECTION',
          menuGroup: 'INSPECTION',
        },
      },
      {
        path: 'inspection/plans',
        name: 'InspectionPlans',
        component: () => import('@/views/inspection/PlanList.vue'),
        meta: {
          title: '巡检计划',
          module: 'INSPECTION',
          menuGroup: 'INSPECTION',
        },
      },
      {
        path: 'inspection/records',
        name: 'InspectionRecords',
        component: () => import('@/views/inspection/RecordList.vue'),
        meta: {
          title: '巡检记录',
          module: 'INSPECTION',
          menuGroup: 'INSPECTION',
        },
      },
      {
        path: 'inspection/records/new',
        name: 'InspectionRecordCreate',
        component: () => import('@/views/inspection/RecordEntry.vue'),
        meta: {
          title: '录入巡检',
          module: 'INSPECTION',
          hidden: true,
          activeMenu: '/inspection/records',
        },
      },
      {
        path: 'inspection/records/:id',
        name: 'InspectionRecordDetail',
        component: () => import('@/views/inspection/RecordDetail.vue'),
        meta: {
          title: '巡检记录详情',
          module: 'INSPECTION',
          hidden: true,
          activeMenu: '/inspection/records',
        },
      },
      {
        path: 'inspection/rectifications',
        name: 'Rectifications',
        component: () => import('@/views/inspection/RectificationList.vue'),
        meta: {
          title: '整改任务',
          module: 'INSPECTION',
          menuGroup: 'INSPECTION',
        },
      },
      {
        path: 'inspection/rectifications/:id',
        name: 'RectificationDetail',
        component: () => import('@/views/inspection/RectificationDetail.vue'),
        meta: {
          title: '整改复核',
          module: 'INSPECTION',
          hidden: true,
          activeMenu: '/inspection/rectifications',
        },
      },
      {
        path: 'complaints',
        name: 'Complaints',
        component: () => import('@/views/complaint/ComplaintList.vue'),
        meta: { title: '投诉处理', module: 'COMPLAINT', icon: 'ChatDotSquare' },
      },
      {
        path: 'complaints/:id',
        name: 'ComplaintDetail',
        component: () => import('@/views/complaint/ComplaintDetail.vue'),
        meta: {
          title: '投诉详情',
          module: 'COMPLAINT',
          hidden: true,
          activeMenu: '/complaints',
        },
      },
      {
        path: 'users',
        name: 'Users',
        component: () => import('@/views/user/UserList.vue'),
        meta: { title: '用户管理', module: 'USER', icon: 'User' },
      },
      {
        path: 'audit-logs',
        name: 'AuditLogs',
        component: () => import('@/views/audit-log/AuditLogList.vue'),
        meta: { title: '审计日志', module: 'AUDIT_LOG', icon: 'Tickets' },
      },
      {
        path: 'admins',
        name: 'Admins',
        component: () => import('@/views/admin/AdminList.vue'),
        meta: {
          title: '管理员账号',
          superAdminOnly: true,
          icon: 'UserFilled',
        },
      },
    ],
  },
  {
    path: '/403',
    name: 'Forbidden',
    component: () => import('@/views/error/ForbiddenView.vue'),
    meta: { title: '无权限', public: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/NotFoundView.vue'),
    meta: { title: '页面不存在', public: true },
  },
]
