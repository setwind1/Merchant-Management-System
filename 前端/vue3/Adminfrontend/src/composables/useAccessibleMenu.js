import { computed } from 'vue'
import { routes } from '@/router/routes'
import { useAuthStore } from '@/stores/auth'
import { MENU_GROUPS } from '@/constants/menu'

/**
 * 根据路由表与登录响应中的 modules 生成当前管理员可见菜单。
 * 路由表是菜单的唯一数据源，meta.module / meta.superAdminOnly 负责权限过滤；
 * meta.menuGroup 表示收进侧边栏分组（分组标题见 constants/menu.js）。
 *
 * 返回的条目有两种：
 * - { type: 'item', path, title, icon, ... }
 * - { type: 'group', key, title, icon, children: [item, ...] }
 */
export function useAccessibleMenu() {
  const auth = useAuthStore()

  return computed(() => {
    const layout = routes.find((record) => record.path === '/')
    const children = (layout?.children || [])
      .filter((record) => !record.meta?.hidden)
      .filter(
        (record) => !record.meta?.module || auth.hasModule(record.meta.module),
      )
      .filter(
        (record) => !record.meta?.superAdminOnly || auth.superAdmin,
      )

    const entries = []
    const groupIndex = new Map()

    children.forEach((record) => {
      const item = {
        type: 'item',
        path: record.path.startsWith('/') ? record.path : `/${record.path}`,
        name: record.name,
        title: record.meta?.title || record.name,
        icon: record.meta?.icon || '',
        module: record.meta?.module || '',
        superAdminOnly: Boolean(record.meta?.superAdminOnly),
      }

      const groupKey = record.meta?.menuGroup
      if (!groupKey) {
        entries.push(item)
        return
      }

      if (!groupIndex.has(groupKey)) {
        const config = MENU_GROUPS[groupKey] || { title: groupKey, icon: '' }
        groupIndex.set(groupKey, entries.length)
        entries.push({
          type: 'group',
          key: groupKey,
          title: config.title || groupKey,
          icon: config.icon || '',
          children: [],
        })
      }
      entries[groupIndex.get(groupKey)].children.push(item)
    })

    return entries
  })
}

/** 把分组菜单摊平为叶子菜单项，用于查找当前路由对应的菜单标题等 */
export function flattenMenu(entries) {
  return (entries || []).flatMap((entry) =>
    entry.type === 'group' ? entry.children : [entry],
  )
}
