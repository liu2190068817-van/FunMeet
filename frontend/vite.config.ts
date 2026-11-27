import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const proxyConfig = {
  '/api': {
    target: process.env.VITE_API_TARGET || 'http://localhost:8080',
    changeOrigin: true,
  },
}

export default defineConfig({
  plugins: [vue()],
  server: {
    host: '127.0.0.1',
    port: 5173,
    allowedHosts: true,
    proxy: proxyConfig,
  },
  preview: {
    host: '127.0.0.1',
    port: 5173,
    allowedHosts: true,
    proxy: proxyConfig,
  },
})
