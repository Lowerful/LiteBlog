/**
 * axios 实例与拦截器——前端的"全局异常处理器"。
 *
 * 职责对应关系：
 * - 请求拦截器 ≈ 后端的 LoginInterceptor：每次请求自动带上 Authorization 头，
 *   业务代码永远不需要手动塞 token（和 UserContext 的"隐式身份"一个道理）
 * - 响应拦截器 ≈ 后端的 GlobalExceptionHandler：统一处理 Result 信封，
 *   code !== 0 时把 message 抛给调用方，401 时清凭据跳登录页
 *
 * 拦截器返回 res.data 而不是 res：调用方拿到的直接是 {code, data, message}，
 * 少一层 .data 解包。约定好信封格式，拦截器才有统一的处理位置——
 * 这是前后端约定统一返回结构的真正红利。
 */
import axios from 'axios'
import router from '../router'
import { clearAuth } from '../composables/auth'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000,
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('liteblog_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const result = response.data
    if (result.code !== 0) {
      // 业务失败（参数错、403/404/409...）：把后端的 message 原样抛给页面展示
      if (result.code === 401) {
        // 401 单独处理：token 过期/伪造，清凭据回登录页
        clearAuth()
        router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
      }
      return Promise.reject(new Error(result.message || '请求失败'))
    }
    return result
  },
  (error) => {
    // HTTP 层失败（网络断、超时、5xx）：没有 Result 信封，构造统一格式
    const message = error.response
      ? `服务器错误（${error.response.status}）`
      : '网络异常，请稍后重试'
    return Promise.reject(new Error(message))
  },
)

export default request
