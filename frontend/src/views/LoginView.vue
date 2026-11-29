<script setup>
// 登录页：表单 → 调接口 → 存凭据 → 跳转。
// redirect query 支持登录守卫"想去哪先记下来"的流程闭环。
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '../api'
import { setLogin } from '../composables/auth'

const route = useRoute()
const router = useRouter()

const username = ref('')
const password = ref('')
const error = ref('')
const submitting = ref(false)

async function submit() {
  error.value = ''
  if (!username.value || !password.value) {
    error.value = '请输入用户名和密码'
    return
  }
  submitting.value = true
  try {
    const result = await login({ username: username.value, password: password.value })
    setLogin(result.data.token, result.data.user)
    router.push(route.query.redirect || '/')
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
      <h2>登录</h2>
      <div v-if="error" class="error-tip">{{ error }}</div>
      <form @submit.prevent="submit">
        <input v-model="username" class="input" placeholder="用户名" autocomplete="username" />
        <input v-model="password" class="input" type="password" placeholder="密码" autocomplete="current-password" />
        <button class="btn btn-primary btn-block" :disabled="submitting">
          {{ submitting ? '登录中...' : '登录' }}
        </button>
      </form>
      <p class="muted">
        还没有账号？
        <router-link to="/register" class="link">去注册</router-link>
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
