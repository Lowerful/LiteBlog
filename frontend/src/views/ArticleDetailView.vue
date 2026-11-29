<script setup>
// 文章详情页：正文 + 点赞 + 评论。单页信息密度最高，也是权限交互最丰富的一页。
// 权限判断全部依赖后端返回的 authorId / likedByMe / canDelete 字段，
// 前端只决定"显示什么按钮"，真正的拦截在服务端——前端权限控制永远只是体验层。
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getArticle, likeArticle, unlikeArticle, deleteArticle,
         listComments, createComment, deleteComment } from '../api'
import { authState, isLoggedIn } from '../composables/auth'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)

const article = ref(null)
const comments = ref([])
const commentTotal = ref(0)
const newComment = ref('')
const error = ref('')
const likeBusy = ref(false)
const commentBusy = ref(false)

const isAuthor = computed(() => isLoggedIn.value && article.value?.authorId === authState.user?.id)

async function load() {
  try {
    const result = await getArticle(id)
    article.value = result.data
    const commentsResult = await listComments(id, { page: 1, size: 50 })
    comments.value = commentsResult.data.list
    commentTotal.value = commentsResult.data.total
  } catch (err) {
    error.value = err.message
  }
}

async function toggleLike() {
  if (!isLoggedIn.value) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  likeBusy.value = true
  try {
    // 点赞接口成功后不返回计数，直接基于本地状态做乐观更新，失败再回滚
    if (article.value.likedByMe) {
      await unlikeArticle(id)
      article.value.likedByMe = false
      article.value.likes--
    } else {
      await likeArticle(id)
      article.value.likedByMe = true
      article.value.likes++
    }
  } catch (err) {
    alert(err.message)
  } finally {
    likeBusy.value = false
  }
}

async function submitComment() {
  if (!newComment.value.trim()) return
  commentBusy.value = true
  try {
    await createComment(id, newComment.value.trim())
    newComment.value = ''
    await load() // 重新拉取，让后端排序与计数保持权威
  } catch (err) {
    alert(err.message)
  } finally {
    commentBusy.value = false
  }
}

async function removeComment(commentId) {
  if (!confirm('确定删除这条评论吗？')) return
  try {
    await deleteComment(id, commentId)
    await load()
  } catch (err) {
    alert(err.message)
  }
}

async function removeArticle() {
  if (!confirm('确定删除这篇文章吗？删除后不可恢复。')) return
  try {
    await deleteArticle(id)
    router.push('/')
  } catch (err) {
    alert(err.message)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div v-if="error" class="error-tip">{{ error }}</div>
    <template v-if="article">
      <div class="card">
        <h1>{{ article.title }}</h1>
        <div class="meta">
          <span>{{ article.authorNickname }}</span>
          <span>{{ article.createdAt?.slice(0, 16).replace('T', ' ') }}</span>
          <span>{{ article.views }} 次浏览</span>
          <span v-if="article.status === 'draft'" class="draft-badge">草稿（仅自己可见）</span>
        </div>
        <div class="tags">
          <span v-for="t in article.tags" :key="t" class="tag">{{ t }}</span>
        </div>
        <pre class="content">{{ article.content }}</pre>
        <div class="actions">
          <button class="btn like-btn" :class="{ liked: article.likedByMe }" :disabled="likeBusy" @click="toggleLike">
            {{ article.likedByMe ? '已赞' : '点赞' }} {{ article.likes }}
          </button>
          <template v-if="isAuthor">
            <router-link :to="`/write/${id}`" class="btn">编辑</router-link>
            <button class="btn btn-danger" @click="removeArticle">删除</button>
          </template>
        </div>
      </div>

      <div class="card">
        <h3>评论（{{ commentTotal }}）</h3>
        <div v-if="isLoggedIn" class="comment-form">
          <textarea v-model="newComment" class="input" rows="2" placeholder="写下你的评论..."></textarea>
          <button class="btn btn-primary" :disabled="commentBusy" @click="submitComment">发表</button>
        </div>
        <p v-else class="muted">登录后才能评论</p>

        <div v-for="c in comments" :key="c.id" class="comment">
          <div class="comment-head">
            <span>{{ c.authorNickname || '匿名' }}</span>
            <span class="muted">{{ c.createdAt?.slice(0, 16).replace('T', ' ') }}</span>
            <button
              v-if="isLoggedIn && (c.authorId === authState.user?.id || isAuthor)"
              class="btn-link"
              @click="removeComment(c.id)"
            >删除</button>
          </div>
          <p>{{ c.content }}</p>
        </div>
        <p v-if="!comments.length" class="muted">还没有评论</p>
      </div>
    </template>
  </div>
</template>

<style scoped>
h1 { font-size: 22px; margin-bottom: 8px; }
.meta { display: flex; gap: 14px; flex-wrap: wrap; margin-bottom: 8px; }
.draft-badge { color: #b26a00; background: #faf1e0; border-radius: 4px; padding: 0 6px; }
.tags { margin-bottom: 12px; }
.tag {
  display: inline-block;
  background: #eef3fb;
  color: #1a6ceb;
  border-radius: 4px;
  padding: 1px 8px;
  font-size: 12px;
  margin-right: 6px;
}
.content {
  font-family: inherit;
  white-space: pre-wrap;
  word-break: break-word;
  border-top: 1px solid #f0f1f3;
  padding-top: 14px;
  margin: 8px 0 14px;
}
.actions { display: flex; gap: 10px; }
.like-btn.liked { color: #c0392b; border-color: #e5b6b0; background: #fbeeea; }
.comment-form { margin: 10px 0 18px; }
.comment-form .input { margin-bottom: 8px; resize: vertical; }
.comment { border-top: 1px solid #f0f1f3; padding: 10px 0; }
.comment-head { display: flex; gap: 12px; align-items: baseline; font-size: 14px; }
.btn-link { border: none; background: none; color: #8a8f99; font-size: 12px; margin-left: auto; }
.btn-link:hover { color: #c0392b; }
</style>
