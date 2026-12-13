import { defineStore } from 'pinia'
import http from '../api/http'

/** Reports about the other side of an errand: the queue, one report, its conversation, closing it. */
export const useReportStore = defineStore('reports', {
  state: () => ({
    items: [],
    total: 0,
    loading: false,
    current: null,
    messages: null,
    openCount: null,
  }),

  actions: {
    /** status: open | resolved | dismissed, or empty for all. */
    async fetchList({ status = 'open', page = 1 } = {}) {
      this.loading = true
      try {
        const { data } = await http.get('/reports', { params: { status: status || undefined, page } })
        this.items = data.data
        this.total = data.meta.total
        if (status === 'open') this.openCount = data.meta.total
      } finally {
        this.loading = false
      }
    },

    /** For the menu's badge; leaves the list on screen alone. */
    async fetchOpenCount() {
      const { data } = await http.get('/reports', { params: { status: 'open' } })
      this.openCount = data.meta.total
    },

    async fetchOne(id) {
      const { data } = await http.get(`/reports/${id}`)
      this.current = data
      return data
    },

    /** Each call is written to the audit log, so fetch only when someone asks to read it. */
    async fetchMessages(id) {
      const { data } = await http.get(`/reports/${id}/messages`)
      this.messages = data
      return data
    },

    /** outcome: resolved (something was done) | dismissed (nothing needed). */
    async close(id, outcome, note) {
      const { data } = await http.post(`/reports/${id}/close`, { outcome, note })
      this.current = data
      if (this.openCount) this.openCount -= 1
      return data
    },
  },
})
