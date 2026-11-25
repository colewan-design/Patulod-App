<template>
  <div>
    <h1 class="page-title">Overview</h1>
    <p class="muted mb-6">Accounts and rider verification at a glance. Counts only.</p>

    <v-skeleton-loader v-if="!stats" type="card" />

    <template v-else>
      <v-card
        v-if="stats.riders.pending > 0"
        color="lime"
        class="pa-6 mb-6 d-flex align-center flex-wrap ga-4"
        :to="{ name: 'riders', query: { status: 'pending' } }"
      >
        <div>
          <div class="text-overline" style="opacity: 0.6">Needs you</div>
          <div class="text-h4 font-weight-bold tabular">{{ stats.riders.pending }} waiting for review</div>
          <div class="text-body-1">Rider applications, oldest first.</div>
        </div>
        <v-spacer />
        <v-btn color="black" size="large" :append-icon="icons.arrow">Review</v-btn>
      </v-card>

      <v-row>
        <v-col v-for="tile in tiles" :key="tile.label" cols="12" sm="6" md="4">
          <v-card class="pa-5" height="100%" :to="tile.to">
            <div class="muted text-body-2">{{ tile.label }}</div>
            <div class="text-h4 font-weight-bold tabular mt-1">{{ tile.value }}</div>
          </v-card>
        </v-col>
      </v-row>
    </template>
  </div>
</template>

<script>
import { mdiArrowRight } from '@mdi/js'
import http, { messageOf } from '../api/http'
import { useSnackbarStore } from '../stores/snackbar'

export default {
  name: 'DashboardView',
  data() {
    return { stats: null, icons: { arrow: mdiArrowRight } }
  },
  computed: {
    tiles() {
      const s = this.stats
      return [
        { label: 'Accounts', value: s.users },
        { label: 'New in the last 7 days', value: s.new_users_7d },
        { label: 'Approved riders', value: s.riders.approved, to: { name: 'riders', query: { status: 'approved' } } },
        { label: 'Waiting for review', value: s.riders.pending, to: { name: 'riders', query: { status: 'pending' } } },
        { label: 'Suspended riders', value: s.riders.suspended, to: { name: 'riders', query: { status: 'suspended' } } },
        { label: 'Service areas on', value: s.service_areas_enabled, to: { name: 'service-areas' } },
      ]
    },
  },
  async created() {
    try {
      const { data } = await http.get('/dashboard')
      this.stats = data
    } catch (error) {
      useSnackbarStore().error(messageOf(error))
    }
  },
}
</script>
