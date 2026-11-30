import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 前端 5173，后端 8080；/api 全部代理过去，前端代码里只写 /api/xxx
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
