import { defineStore } from 'pinia'
import http from '../api/http'

export const useServiceAreaStore = defineStore('serviceAreas', {
  state: () => ({
    areas: [],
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

    async update(id, changes) {
      const { data } = await http.patch(`/service-areas/${id}`, changes)
      this.areas = this.areas.map((area) => (area.id === id ? data : area))
      return data
    },
  },
})
