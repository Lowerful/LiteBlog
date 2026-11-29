<script setup>
// 全局布局：导航栏 + 路由出口。
// 头像上传入口收在导航栏右上角——点自己的头像即选文件上传，
// 上传成功后后端返回新 URL，同步更新本地用户状态，头像立即刷新。
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { authState, isLoggedIn, setUser, clearAuth } from './composables/auth'
import { uploadAvatar } from './api'

const router = useRouter()
const avatarInput = ref(null)
const uploading = ref(false)

function onAvatarChange(event) {
  const file = event.target.files[0]
  event.target.value = '' // 允许重复选同一个文件
  if (!file) return
  const formData = new FormData()
  formData.append('file', file)
  uploading.value = true
  uploadAvatar(formData)
    .then((result) => setUser({ ...authState.user, avatar: result.data }))
    .catch((err) => alert(err.message))
    .finally(() => (uploading.value = false))
}

function logout() {
  clearAuth()
  router.push('/')
}
</script>

<template>
  <nav class="nav">
    <div class="nav-inner">
      <router-link to="/" class="brand">LiteBlog</router-link>
      <div class="nav-right">
        <template v-if="isLoggedIn">
          <router-link to="/write" class="btn btn-primary">写作</router-link>
          <!-- 隐藏的 file input + 点击头像触发，是最朴素的"自定义上传按钮" -->
          <input ref="avatarInput" type="file" accept="image/*" hidden @change="onAvatarChange" />
          <span class="user-chip" :title="uploading ? '上传中...' : '点击更换头像'" @click="avatarInput.click()">
            <img v-if="authState.user?.avatar" class="avatar" :src="authState.user.avatar" alt="头像" />
            <span v-else class="avatar avatar-placeholder">{{ (authState.user?.nickname || '?')[0] }}</span>
            <span>{{ authState.user?.nickname }}</span>
          </span>
          <button class="btn" @click="logout">退出</button>
        </template>
        <template v-else>
          <router-link to="/login" class="btn">登录</router-link>
          <router-link to="/register" class="btn btn-primary">注册</router-link>
        </template>
      </div>
    </div>
  </nav>
  <router-view />
</template>

<style scoped>
.nav {
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
  position: sticky;
  top: 0;
  z-index: 10;
}
.nav-inner {
  max-width: 760px;
  margin: 0 auto;
  padding: 12px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.brand { font-size: 20px; font-weight: 600; color: #1a6ceb; }
.nav-right { display: flex; align-items: center; gap: 10px; }
.user-chip {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  font-size: 14px;
}
.avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  object-fit: cover;
}
.avatar-placeholder {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #1a6ceb;
  color: #fff;
  font-size: 14px;
}
</style>
