import { defineStore } from 'pinia'
import http from '../api/http'

/** Errands for moderation: the list, one errand in detail, calling one off, and frequent cancellers. */
export const useErrandStore = defineStore('errands', {
  state: () => ({
    items: [],
    total: 0,
    loading: false,
    current: null,
    reviews: null,
  }),

  actions: {
    /** status: active | in_progress | open | completed | cancelled | expired, or empty for all. */
    async fetchList({ status = 'active', category = '', search = '', page = 1 } = {}) {
      this.loading = true
      try {
        const { data } = await http.get('/errands', {
          params: { status: status || undefined, category: category || undefined, search: search || undefined, page },
        })
        this.items = data.data
        this.total = data.meta.total
      } finally {
        this.loading = false
      }
    },

    async fetchOne(id) {
      const { data } = await http.get(`/errands/${id}`)
      this.current = data
      return data
    },

    /** Komyuter calls it off. Both sides see the reason; it goes in the audit log. */
    async cancel(id, reason) {
      const { data } = await http.post(`/errands/${id}/cancel`, { reason })
      this.current = data
      return data
    },

    async fetchCancellationReviews() {
      const { data } = await http.get('/cancellation-reviews')
      this.reviews = data
      return data
    },
  },
})
