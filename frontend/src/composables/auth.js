/**
 * 登录状态管理：一个模块级 reactive 对象 + 若干操作函数。
 *
 * 为什么不用 Pinia：全局状态只有一个"当前用户"，一个 composable 就能讲清楚
 * "模块级变量天然单例"这个原理。等状态多到互相牵扯，再上状态库不迟——
 * 工具复杂度应该由问题规模决定。
 *
 * token 存 localStorage 的取舍（第 9 步的教学重点）：
 * - localStorage：容量大、过期机制可控，但任何 JS 都能读 → XSS 风险
 * - Cookie(HttpOnly)：JS 读不到、天然防 XSS，但有 CSRF 风险、需后端配合
 * 当前是学习和演示优先，选 localStorage；真实项目上线前要正视 XSS 防护
 * （Vue 模板默认转义插值已经挡掉了最常见的注入路径）
 */
import { reactive, computed } from 'vue'

const TOKEN_KEY = 'liteblog_token'
const USER_KEY = 'liteblog_user'

const state = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: JSON.parse(localStorage.getItem(USER_KEY) || 'null'),
})

const isLoggedIn = computed(() => !!state.token)

function setLogin(token, user) {
  state.token = token
  state.user = user
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

function setUser(user) {
  state.user = user
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

function clearAuth() {
  state.token = ''
  state.user = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export { state as authState, isLoggedIn, setLogin, setUser, clearAuth }
