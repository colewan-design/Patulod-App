import { defineStore } from 'pinia'
import http, { ensureCsrf } from '../api/http'

/** The signed-in administrator. Sign-in is two steps: password, then the emailed code. */
export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null,
    checked: false,
  }),

  getters: {
    signedIn: (state) => state.user !== null,
  },

  actions: {
    /** Picks up an existing session once, on the first navigation. */
    async restore() {
      if (this.checked) return
      try {
        await ensureCsrf()
        const { data } = await http.get('/me')
        this.user = data
      } catch {
        this.user = null
      } finally {
        this.checked = true
      }
    },

    async requestCode(email, password) {
      await ensureCsrf()
      await http.post('/login', { email, password })
    },

    async verify(code) {
      const { data } = await http.post('/login/verify', { code })
      this.user = data
    },

    async logout() {
      try {
        await http.post('/logout')
      } finally {
        this.user = null
      }
    },
  },
})
