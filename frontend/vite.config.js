import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return { plugins: [vue()], server: { port: 5173, strictPort: true, proxy: { '/app': { target: env.LEASE_API_TARGET || 'http://127.0.0.1:8081', changeOrigin: true } } } }
})
