<script setup>
// 文章列表页（首页）：分页卡片列表。
// 分页状态只保留页码，每页条数固定 10——教学项目不做参数面板，
// 把注意力留给"watchEffect + 响应式分页"的惯用法。
import { ref, watchEffect } from 'vue'
import { listArticles } from '../api'

const articles = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const loading = ref(false)
const error = ref('')

watchEffect(async () => {
  loading.value = true
  error.value = ''
  try {
    const result = await listArticles({ page: page.value, size })
    articles.value = result.data.list
    total.value = result.data.total
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
})

function totalPages() {
  return Math.max(1, Math.ceil(total.value / size))
}
</script>

<template>
  <div class="page">
    <div v-if="error" class="error-tip">{{ error }}</div>
    <div v-if="loading && !articles.length" class="muted">加载中...</div>

    <article v-for="a in articles" :key="a.id" class="card article-card">
      <router-link :to="`/articles/${a.id}`">
        <h3>{{ a.title }}</h3>
      </router-link>
      <p class="summary">{{ a.summary || '（暂无摘要）' }}</p>
      <div class="meta">
        <span>{{ a.authorNickname || '匿名' }}</span>
        <span>{{ a.createdAt?.slice(0, 10) }}</span>
        <span>{{ a.views ?? 0 }} 次浏览</span>
        <span v-if="a.tags?.length">{{ a.tags.join(' / ') }}</span>
      </div>
    </article>

    <div v-if="!loading && !articles.length" class="card muted">还没有文章，来写第一篇吧</div>

    <div class="pager">
      <button class="btn" :disabled="page <= 1" @click="page--">上一页</button>
      <span class="muted">{{ page }} / {{ totalPages() }}</span>
      <button class="btn" :disabled="page >= totalPages()" @click="page++">下一页</button>
    </div>
  </div>
</template>

<style scoped>
.article-card h3 { font-size: 17px; margin-bottom: 6px; }
.article-card h3:hover { color: #1a6ceb; }
.summary {
  color: #5c6067;
  font-size: 14px;
  margin-bottom: 10px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.meta { display: flex; gap: 14px; flex-wrap: wrap; }
.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-top: 8px;
}
</style>
