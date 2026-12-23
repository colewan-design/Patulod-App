import { defineStore } from 'pinia'
import http from '../api/http'

/** Accounts: finding one, its record, suspending it and letting it back in. */
export const useUserStore = defineStore('users', {
  state: () => ({
    items: [],
    total: 0,
    loading: false,
    current: null,
  }),

  actions: {
    /** filter: customers | riders | admins | reported | suspended, or empty for everyone. */
    async fetchList({ filter = '', search = '', page = 1 } = {}) {
      this.loading = true
      try {
        const { data } = await http.get('/users', { params: { filter: filter || undefined, search: search || undefined, page } })
        this.items = data.data
        this.total = data.meta.total
      } finally {
        this.loading = false
      }
    },

    async fetchOne(id) {
      const { data } = await http.get(`/users/${id}`)
      this.current = data
      return data
    },

    async suspend(id, reason) {
      const { data } = await http.post(`/users/${id}/suspend`, { reason })
      this.current = data
      return data
    },

    async warn(id, reason) {
      const { data } = await http.post(`/users/${id}/warn`, { reason })
      this.current = data
      return data
    },

    async reinstate(id) {
      const { data } = await http.post(`/users/${id}/reinstate`)
      this.current = data
      return data
    },
  },
})
