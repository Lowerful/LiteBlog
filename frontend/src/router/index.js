/**
 * 路由表 + 登录守卫。
 *
 * meta.requiresAuth 是"这个页面需要登录"的声明式标记，
 * 全局前置守卫统一拦截——权限判断收敛在一处，页面组件自己不用检查。
 * 这和后端拦截器的"默认保护 + 白名单"是同一个思想在另一端的投影。
 */
import { createRouter, createWebHistory } from 'vue-router'
import { isLoggedIn } from '../composables/auth'

const routes = [
  { path: '/', name: 'list', component: () => import('../views/ArticleListView.vue') },
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') },
  { path: '/register', name: 'register', component: () => import('../views/RegisterView.vue') },
  { path: '/articles/:id', name: 'detail', component: () => import('../views/ArticleDetailView.vue') },
  { path: '/write', name: 'write', component: () => import('../views/WriteView.vue'), meta: { requiresAuth: true } },
  { path: '/write/:id', name: 'edit', component: () => import('../views/WriteView.vue'), meta: { requiresAuth: true } },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth && !isLoggedIn.value) {
    // 记住想去哪，登录完送回去
    return { path: '/login', query: { redirect: to.fullPath } }
  }
})

export default router
