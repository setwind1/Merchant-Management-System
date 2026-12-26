/**
 * 侧边栏分组菜单配置。
 * 使用方式：在路由 meta 中写 menuGroup: 'INSPECTION'，useAccessibleMenu 会把它们收纳进同名分组。
 * 分组标题与图标只在这里维护。
 */
export const MENU_GROUPS = {
  CONTENT: {
    key: 'CONTENT',
    title: '公告与任务',
    icon: 'Bell',
  },
  INSPECTION: {
    key: 'INSPECTION',
    title: '巡检管理',
    icon: 'Calendar',
  },
}
