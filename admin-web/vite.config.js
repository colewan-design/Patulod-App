import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vuetify from 'vite-plugin-vuetify'

// The API the dev server forwards to. The portal and API share an origin through
// this proxy, so the session cookie and CSRF token work without CORS.
const api = process.env.PATULOD_API ?? 'http://localhost:8100'

// In production the portal lives under /admin/ on the API's own host
// (deploy/nginx/komyuter.com.conf), so the session cookie stays same-origin.
export default defineConfig(({ command }) => ({
  base: command === 'build' ? '/admin/' : '/',
  plugins: [vue(), vuetify({ autoImport: true })],
  server: {
    port: 5180,
    strictPort: true,
    proxy: {
      '/api': api,
      '/sanctum': api,
    },
  },
}))
