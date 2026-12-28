import vue from '@vitejs/plugin-vue'
import tailwindcss from '@tailwindcss/vite'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  // 读取环境变量：VITE_PROXY_TARGET 可覆盖默认网关地址
  const env = loadEnv(mode, process.cwd(), '')
  return {
    plugins: [vue(), tailwindcss()],
    server: {
      host: '0.0.0.0',
      port: 5173,
      proxy: {
        // 开发环境把 /api 前缀转发到网关，并去掉前缀
        '/api': {
          target: env.VITE_PROXY_TARGET || 'http://localhost:10010',
          changeOrigin: true,
          rewrite: (requestPath) => requestPath.replace(/^\/api/, ''),
        },
        // 原生 video 请求不带 Axios 的 Bearer 令牌；开发环境静态文件直连媒体服务。
        // 可用 VITE_MEDIA_FILE_PROXY_TARGET 覆盖媒体服务地址。
        '/mds/files': {
          target: env.VITE_MEDIA_FILE_PROXY_TARGET || 'http://localhost:8093',
          changeOrigin: true,
          rewrite: (requestPath) => requestPath.replace(/^\/mds/, ''),
        },
        // 上传等带鉴权的媒体 API 仍转发到网关。
        '/mds': {
          target: env.VITE_PROXY_TARGET || 'http://localhost:10010',
          changeOrigin: true,
        },
      },
    },
  }
})
