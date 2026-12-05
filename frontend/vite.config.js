import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// In development the React app talks to the Spring Boot backend through this proxy,
// so the browser never hits CORS and the code can use relative URLs (/api, /ws).
const backend = process.env.VITE_BACKEND_URL || 'http://localhost:8080'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: backend, changeOrigin: true },
      '/ws': { target: backend, ws: true, changeOrigin: true },
    },
  },
})
