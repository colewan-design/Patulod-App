<template>
  <div>
    <h1 class="page-title">Overview</h1>
    <p class="muted mb-6">Accounts, riders and errands at a glance. Counts only.</p>

    <v-skeleton-loader v-if="!stats" type="card" />

    <template v-else>
      <v-card
        v-if="stats.reports.open > 0"
        color="lime"
        class="pa-6 mb-6 d-flex align-center flex-wrap ga-4"
        :to="{ name: 'reports', query: { status: 'open' } }"
      >
        <div>
          <div class="text-overline" style="opacity: 0.6">Needs you</div>
          <div class="text-h4 font-weight-bold tabular">
            {{ stats.reports.open }} open {{ stats.reports.open === 1 ? 'report' : 'reports' }}
          </div>
          <div v-if="stats.reports.urgent" class="text-body-1 font-weight-bold">{{ stats.reports.urgent }} about safety or harassment: answer today.</div>
          <div v-else class="text-body-1">Something went wrong between a customer and a rider.</div>
        </div>
        <v-spacer />
        <v-btn color="black" size="large" :append-icon="icons.arrow">Read</v-btn>
      </v-card>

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

      <v-card
        v-if="stats.license_renewals > 0"
        color="lime"
        class="pa-6 mb-6 d-flex align-center flex-wrap ga-4"
        :to="{ name: 'riders', query: { status: 'renewals' } }"
      >
        <div>
          <div class="text-overline" style="opacity: 0.6">Needs you</div>
          <div class="text-h4 font-weight-bold tabular">
            {{ stats.license_renewals }} renewed {{ stats.license_renewals === 1 ? 'license' : 'licenses' }}
          </div>
          <div class="text-body-1">Riders whose old license has expired can't take errands until you check.</div>
        </div>
        <v-spacer />
        <v-btn color="black" size="large" :append-icon="icons.arrow">Check</v-btn>
      </v-card>

      <v-card
        v-if="stats.cancellation_reviews > 0"
        color="lime"
        class="pa-6 mb-6 d-flex align-center flex-wrap ga-4"
        :to="{ name: 'errands', query: { status: 'cancellations' } }"
      >
        <div>
          <div class="text-overline" style="opacity: 0.6">Needs you</div>
          <div class="text-h4 font-weight-bold tabular">
            {{ stats.cancellation_reviews }} {{ stats.cancellation_reviews === 1 ? 'account cancels' : 'accounts cancel' }} often
          </div>
          <div class="text-body-1">Read their reasons and decide whether to act.</div>
        </div>
        <v-spacer />
        <v-btn color="black" size="large" :append-icon="icons.arrow">Look</v-btn>
      </v-card>

      <v-row>
        <v-col v-for="tile in tiles" :key="tile.label" cols="12" sm="6" md="4">
          <v-card class="pa-5" height="100%" :to="tile.to">
            <div class="muted text-body-2">{{ tile.label }}</div>
            <div class="text-h4 font-weight-bold tabular mt-1">{{ tile.value }}</div>
          </v-card>
        </v-col>
      </v-row>

      <h2 class="text-h6 font-weight-bold mt-8 mb-3">Errands</h2>
      <v-row>
        <v-col v-for="tile in errandTiles" :key="tile.label" cols="12" sm="6" md="4">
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
        { label: 'Accounts', value: s.users, to: { name: 'users' } },
        { label: 'New in the last 7 days', value: s.new_users_7d },
        { label: 'Approved riders', value: s.riders.approved, to: { name: 'riders', query: { status: 'approved' } } },
        { label: 'Waiting for review', value: s.riders.pending, to: { name: 'riders', query: { status: 'pending' } } },
        { label: 'Suspended riders', value: s.riders.suspended, to: { name: 'riders', query: { status: 'suspended' } } },
        { label: 'Suspended accounts', value: s.suspended_users, to: { name: 'users', query: { filter: 'suspended' } } },
        { label: 'Reports in the last 7 days', value: s.reports.filed_7d, to: { name: 'reports', query: { status: 'all' } } },
        { label: 'Service areas on', value: s.service_areas_enabled, to: { name: 'service-areas' } },
      ]
    },
    errandTiles() {
      const e = this.stats.errands
      return [
        { label: 'Open for offers now', value: e.open, to: { name: 'errands', query: { status: 'open' } } },
        { label: 'With a rider now', value: e.in_progress, to: { name: 'errands', query: { status: 'in_progress' } } },
        { label: 'Posted in the last 7 days', value: e.posted_7d, to: { name: 'errands', query: { status: 'all' } } },
        { label: 'Done in the last 7 days', value: e.completed_7d, to: { name: 'errands', query: { status: 'completed' } } },
        { label: 'Cancelled in the last 7 days', value: e.cancelled_7d, to: { name: 'errands', query: { status: 'cancelled' } } },
        { label: 'Expired in the last 7 days', value: e.expired_7d, to: { name: 'errands', query: { status: 'expired' } } },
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
