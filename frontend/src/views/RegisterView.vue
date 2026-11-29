<script setup>
// 注册页。前端校验做"体验层"的快速反馈（不让用户等一次注定失败的网络请求），
// 后端校验依然是权威——两层校验各管一头，互不信任也互不替代。
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '../api'
import { setLogin } from '../composables/auth'

const router = useRouter()
const username = ref('')
const password = ref('')
const nickname = ref('')
const error = ref('')
const submitting = ref(false)

async function submit() {
  error.value = ''
  // 与后端 RegisterRequest 注解一致的格式校验，纯粹为了即时反馈
  if (!/^[a-zA-Z0-9_]{4,20}$/.test(username.value)) {
    error.value = '用户名只能是 4-20 位字母、数字或下划线'
    return
  }
  if (password.value.length < 6 || password.value.length > 32) {
    error.value = '密码长度必须在 6-32 位之间'
    return
  }
  submitting.value = true
  try {
    await register({
      username: username.value,
      password: password.value,
      nickname: nickname.value || undefined,
    })
    // 后端 register 只返回 UserVO（不签发 token），注册成功后调登录拿凭据。
    // 这里没有任何额外校验必要——刚注册的账号必然能登录
    const loginResult = await login({ username: username.value, password: password.value })
    setLogin(loginResult.data.token, loginResult.data.user)
    router.push('/')
  } catch (err) {
    error.value = err.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="card auth-card">
      <h2>注册</h2>
      <div v-if="error" class="error-tip">{{ error }}</div>
      <form @submit.prevent="submit">
        <input v-model="username" class="input" placeholder="用户名（4-20 位字母数字下划线）" />
        <input v-model="password" class="input" type="password" placeholder="密码（6-32 位）" />
        <input v-model="nickname" class="input" placeholder="昵称（可选）" />
        <button class="btn btn-primary btn-block" :disabled="submitting">
          {{ submitting ? '注册中...' : '注册' }}
        </button>
      </form>
      <p class="muted">
        已有账号？
        <router-link to="/login" class="link">去登录</router-link>
      </p>
    </div>
  </div>
</template>

<style scoped>
.auth-card { max-width: 380px; margin: 40px auto 0; }
h2 { margin-bottom: 16px; font-size: 18px; }
.input { margin-bottom: 12px; }
.btn-block { width: 100%; margin-top: 4px; }
.link { color: #1a6ceb; }
</style>
