import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Vite 配置：插件 + 开发代理。
//
// dev proxy 的作用：开发期浏览器请求 localhost:5173/api/xxx，
// Vite 在服务端把请求转发给 localhost:8080——浏览器看到的始终是同源请求，
// 根本不会触发 CORS。它解决的是"开发期"的跨域；后端 WebMvcConfig 里的
// CORS 配置解决的是"生产/直连"场景。两处配置互为对照，不是重复。
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/uploads': { target: 'http://localhost:8080', changeOrigin: true },
    },
  },
})
