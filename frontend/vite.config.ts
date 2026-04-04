import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import fs from 'node:fs'
import path from 'node:path'

const certDir = path.resolve(__dirname, '../certs')
const certFile = path.join(certDir, 'localhost.crt')
const keyFile = path.join(certDir, 'localhost.key')
const useDevTls = process.env.VITE_DEV_TLS === 'true'
const hasLocalTlsCerts = useDevTls && fs.existsSync(certFile) && fs.existsSync(keyFile)

const backendProxyTarget = process.env.VITE_PROXY_TARGET || (useDevTls ? 'https://localhost:8443' : 'http://localhost:8080')

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    https: hasLocalTlsCerts
      ? {
          cert: fs.readFileSync(certFile),
          key: fs.readFileSync(keyFile),
        }
      : undefined,
    proxy: {
      '/uploads': {
        target: backendProxyTarget,
        changeOrigin: true,
        secure: false,
      }
    }
  }
})
