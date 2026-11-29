<script setup>
// 写作页：新建与编辑复用同一个组件，靠路由有没有 :id 区分。
// 存草稿/发布是同一个请求体的 status 字段差异——按钮只是"预设值不同的提交"，
// 不需要两个接口、两个页面。
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getArticle, createArticle, updateArticle } from '../api'

const route = useRoute()
const router = useRouter()
const editId = route.params.id ? Number(route.params.id) : null

const title = ref('')
const summary = ref('')
const content = ref('')
const error = ref('')
const busy = ref(false)
const loaded = ref(!editId) // 新建模式无需加载

if (editId) {
  onMounted(async () => {
    try {
      const result = await getArticle(editId)
      title.value = result.data.title
      summary.value = result.data.summary || ''
      content.value = result.data.content
      loaded.value = true
    } catch (err) {
      error.value = err.message
    }
  })
}

async function save(status) {
  error.value = ''
  if (!title.value.trim()) { error.value = '标题不能为空'; return }
  if (!content.value.trim()) { error.value = '正文不能为空'; return }
  busy.value = true
  const payload = {
    title: title.value.trim(),
    summary: summary.value.trim() || undefined,
    content: content.value,
    status,
  }
  try {
    if (editId) {
      await updateArticle(editId, payload)
    } else {
      const result = await createArticle(payload)
      if (status === 'published') {
        router.push(`/articles/${result.data}`)
        return
      }
    }
    // 草稿存完回首页（草稿在列表里可见性由后端权限规则控制）
    router.push('/')
  } catch (err) {
    error.value = err.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="card">
      <h2>{{ editId ? '编辑文章' : '写文章' }}</h2>
      <div v-if="error" class="error-tip">{{ error }}</div>
      <template v-if="loaded">
        <input v-model="title" class="input title-input" placeholder="标题" maxlength="100" />
        <input v-model="summary" class="input" placeholder="摘要（留空则自动截取正文前 100 字）" maxlength="255" />
        <textarea v-model="content" class="input content-input" placeholder="正文（支持纯文本）"></textarea>
        <div class="actions">
          <button class="btn btn-primary" :disabled="busy" @click="save('published')">
            {{ busy ? '保存中...' : '发布' }}
          </button>
          <button class="btn" :disabled="busy" @click="save('draft')">存草稿</button>
        </div>
      </template>
      <p v-else class="muted">加载中...</p>
    </div>
  </div>
</template>

<style scoped>
h2 { font-size: 18px; margin-bottom: 16px; }
.title-input { font-size: 17px; font-weight: 500; margin-bottom: 10px; }
.input { margin-bottom: 10px; }
.content-input {
  min-height: 320px;
  resize: vertical;
  font-family: inherit;
  line-height: 1.7;
}
.actions { display: flex; gap: 10px; }
</style>
