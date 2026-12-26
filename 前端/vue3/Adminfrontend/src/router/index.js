import { createRouter, createWebHistory } from 'vue-router'
import { routes } from './routes'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior() {
    return { top: 0 }
  },
})

router.beforeEach((to) => {
  // 路由守卫只能在 app.use(pinia) 之后执行，这里调用 useAuthStore 是安全的
  const auth = useAuthStore()

  if (to.meta.public) {
    // 已登录用户访问登录页时直接回首页
    if (to.name === 'Login' && auth.isLoggedIn) {
      return { path: '/dashboard' }
    }
    return true
  }

  if (!auth.isLoggedIn) {
    return {
      path: '/login',
      query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {},
    }
  }

  if (to.meta.module && !auth.hasModule(to.meta.module)) {
    return { name: 'Forbidden' }
  }

  if (to.meta.superAdminOnly && !auth.superAdmin) {
    return { name: 'Forbidden' }
  }

  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · 商户管理系统管理端` : '商户管理系统 · 管理端'
})

export default router
