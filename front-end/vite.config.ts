import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    devtools: env.VITE_DEVTOOLS === 'true' ? { apply: 'serve' } : false,

    plugins: [react(), tailwindcss()],
    resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
    server: {
      // BE không bật CORS nên phải đi qua proxy. Token chỉ nằm ở tiến trình dev, không vào mã gửi cho trình duyệt.
      proxy: env.DEV_API_TARGET
        ? {
            '/api': {
              target: env.DEV_API_TARGET,
              headers: env.DEV_API_TOKEN ? { Authorization: `Bearer ${env.DEV_API_TOKEN}` } : undefined,
            },
          }
        : undefined,
    },
  }
})
