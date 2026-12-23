import { defineStore } from 'pinia'
import http from '../api/http'

export const useServiceAreaStore = defineStore('serviceAreas', {
  state: () => ({
    areas: [],
    outside: [],
    loading: false,
  }),

  actions: {
    async fetch() {
      this.loading = true
      try {
        const { data } = await http.get('/service-areas')
        this.areas = data
      } finally {
        this.loading = false
      }
    },

    /** Requests from towns we don't serve: [{ month: '2026-12', town, requests }]. */
    async fetchOutside() {
      const { data } = await http.get('/outside-areas')
      this.outside = data
    },

    async update(id, changes) {
      const { data } = await http.patch(`/service-areas/${id}`, changes)
      this.areas = this.areas.map((area) => (area.id === id ? data : area))
      return data
    },
  },
})
