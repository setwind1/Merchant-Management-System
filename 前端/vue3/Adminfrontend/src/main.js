import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'
import '@/styles/index.css'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(router)
app.use(ElementPlus, { locale: zhCn })

// 统一处理未授权（401 / 10002）：request.js 只清 session 并派发事件，
// 这里负责清 Pinia 状态并跳转登录页，多个并发 401 只跳转一次。
let handlingUnauthorized = false
window.addEventListener('admin:unauthorized', () => {
  if (handlingUnauthorized) return
  handlingUnauthorized = true

  const auth = useAuthStore(pinia)
  const dict = useDictStore(pinia)
  const current = router.currentRoute.value
  const redirect = current.fullPath
  auth.clear()
  dict.clear()

  const done =
    current.path === '/login'
      ? Promise.resolve()
      : router.replace({
          path: '/login',
          query:
            redirect && redirect !== '/' && redirect !== '/login'
              ? { redirect }
              : undefined,
        })
  done
    .catch(() => {})
    .finally(() => {
      handlingUnauthorized = false
    })
})

app.mount('#app')
