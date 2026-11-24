import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
// Ambienti: `npm run dev` (development), `npm run build:test` (test), `npm run build` (production).
// Le variabili si trovano nei file .env.<modalità>.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    plugins: [react()],
    server: {
      port: 5173,
      proxy: {
        // In sviluppo le chiamate /api vengono girate al backend Spring Boot
        '/api': {
          target: env.VITE_BACKEND_URL || 'http://localhost:8080',
          changeOrigin: true,
        },
      },
    },
  }
})
