import { defineStore } from 'pinia'
import http from '../api/http'

/** Rider applications: the review queue, one application in detail, and decisions on it. */
export const useRiderStore = defineStore('riders', {
  state: () => ({
    items: [],
    total: 0,
    loading: false,
    current: null,
    pendingCount: null,
  }),

  actions: {
    /** status `renewals`: approved riders whose renewed license waits for a check. */
    async fetchList({ status = 'pending', search = '', page = 1 } = {}) {
      this.loading = true
      try {
        const { data } = await http.get('/rider-applications', { params: { ...(status === 'renewals' ? { renewals: 1 } : { status }), search: search || undefined, page } })
        this.items = data.data
        this.total = data.meta.total
        if (status === 'pending' && !search) this.pendingCount = data.meta.total
      } finally {
        this.loading = false
      }
    },

    async fetchOne(id) {
      const { data } = await http.get(`/rider-applications/${id}`)
      this.current = data
      return data
    },

    /**
     * action: approve | reject | suspend | reinstate | renewal/approve | renewal/reject. Rejections and
     * suspensions need a `reason`, approvals the `checks` made, renewals the `document` looked at.
     */
    async decide(id, action, body) {
      const { data } = await http.post(`/rider-applications/${id}/${action}`, body ?? {})
      // The reply carries freshly signed photo links. Keep the ones on screen when the
      // photos are the same, so a decision doesn't re-download them (and log three more views).
      const sameDocs = (a = [], b = []) => a.length === b.length && a.every((d, i) => d.id === b[i]?.id)
      this.current = sameDocs(this.current?.documents, data.documents) ? { ...data, documents: this.current.documents } : data
      this.pendingCount = null
      return data
    },
  },
})
