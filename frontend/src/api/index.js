/**
 * 所有后端接口的声明清单：每个函数 = 一个 REST 端点。
 * 页面只 import 函数、不直接碰 axios——接口地址集中一处，
 * 后端改路径时全项目只有一个文件要动。
 */
import request from './request'

// ---- 认证 ----
export const register = (data) => request.post('/auth/register', data)
export const login = (data) => request.post('/auth/login', data)
export const getMe = () => request.get('/users/me')
export const uploadAvatar = (formData) =>
  request.post('/users/me/avatar', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })

// ---- 文章 ----
export const listArticles = (params) => request.get('/articles', { params })
export const getArticle = (id) => request.get(`/articles/${id}`)
export const createArticle = (data) => request.post('/articles', data)
export const updateArticle = (id, data) => request.put(`/articles/${id}`, data)
export const deleteArticle = (id) => request.delete(`/articles/${id}`)
export const likeArticle = (id) => request.post(`/articles/${id}/like`)
export const unlikeArticle = (id) => request.delete(`/articles/${id}/like`)

// ---- 评论 ----
export const listComments = (articleId, params) =>
  request.get(`/articles/${articleId}/comments`, { params })
export const createComment = (articleId, content) =>
  request.post(`/articles/${articleId}/comments`, { content })
export const deleteComment = (articleId, commentId) =>
  request.delete(`/articles/${articleId}/comments/${commentId}`)
