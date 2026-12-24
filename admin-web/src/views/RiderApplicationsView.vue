<template>
  <div>
    <h1 class="page-title">Riders</h1>
    <p class="muted mb-6">Applications waiting for review come oldest first. Open one to see the photos and decide.</p>

    <v-card>
      <div class="d-flex flex-wrap align-center ga-4 px-4 pt-3">
        <v-tabs v-model="status" color="black" density="comfortable" @update:model-value="changeStatus">
          <v-tab v-for="tab in tabs" :key="tab.value" :value="tab.value" class="text-none">{{ tab.label }}</v-tab>
        </v-tabs>
        <v-spacer />
        <v-text-field
          v-model="search"
          :prepend-inner-icon="icons.search"
          placeholder="Name, email or plate"
          density="compact"
          hide-details
          clearable
          style="max-width: 280px"
          @update:model-value="searchSoon"
        />
      </div>
      <v-divider class="mt-3" />

      <v-data-table-server
        class="clickable-rows"
        :headers="headers"
        :items="items"
        :items-length="total"
        :loading="loading"
        :page="page"
        :items-per-page="20"
        :items-per-page-options="[20]"
        :no-data-text="emptyText"
        @update:page="goToPage"
        @click:row="open"
      >
        <template #[`item.applicant`]="{ item }">
          <div class="font-weight-medium">{{ item.applicant.name }}</div>
          <div class="muted text-body-2">{{ item.applicant.email }}</div>
        </template>
        <template #[`item.mobile`]="{ item }">
          <span class="tabular">{{ formatMobile(item.applicant.mobile) }}</span>
        </template>
        <template #[`item.license_expires_on`]="{ item }">
          <span :class="{ 'text-error font-weight-medium': expiresSoon(item) }">{{ formatDate(item.license_expires_on) }}</span>
        </template>
        <template #[`item.submitted_at`]="{ item }">
          <div>{{ formatRelative(item.submitted_at) }}</div>
          <div class="muted text-body-2">{{ formatDateTime(item.submitted_at) }}</div>
        </template>
      </v-data-table-server>
    </v-card>
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiMagnify } from '@mdi/js'
import { useRiderStore } from '../stores/riders'
import { useSnackbarStore } from '../stores/snackbar'
import { messageOf } from '../api/http'
import { date, dateTime, daysUntil, mobile, relative } from '../utils/format'

const STATUSES = ['pending', 'renewals', 'approved', 'rejected', 'suspended']

export default {
  name: 'RiderApplicationsView',
  data() {
    return {
      status: STATUSES.includes(this.$route.query.status) ? this.$route.query.status : 'pending',
      search: this.$route.query.search ?? '',
      page: 1,
      timer: null,
      icons: { search: mdiMagnify },
      tabs: [
        { value: 'pending', label: 'Waiting' },
        { value: 'renewals', label: 'Renewed licenses' },
        { value: 'approved', label: 'Approved' },
        { value: 'rejected', label: 'Rejected' },
        { value: 'suspended', label: 'Suspended' },
      ],
      headers: [
        { title: 'Applicant', key: 'applicant', sortable: false },
        { title: 'Mobile', key: 'mobile', sortable: false },
        { title: 'Plate', key: 'plate_number', sortable: false },
        { title: 'License expires', key: 'license_expires_on', sortable: false },
        { title: 'Submitted', key: 'submitted_at', sortable: false },
      ],
    }
  },
  computed: {
    ...mapState(useRiderStore, ['items', 'total', 'loading']),
    emptyText() {
      if (this.search) return 'No riders match that search.'
      return { pending: 'Nobody is waiting for review.', renewals: 'No renewed licenses to check.' }[this.status] ?? 'None yet.'
    },
  },
  created() {
    this.load()
  },
  beforeUnmount() {
    clearTimeout(this.timer)
  },
  methods: {
    ...mapActions(useRiderStore, ['fetchList']),
    async load() {
      this.$router.replace({ query: { status: this.status, ...(this.search ? { search: this.search } : {}) } })
      try {
        await this.fetchList({ status: this.status, search: this.search, page: this.page })
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      }
    },
    changeStatus() {
      this.page = 1
      this.load()
    },
    searchSoon() {
      clearTimeout(this.timer)
      this.timer = setTimeout(() => {
        this.page = 1
        this.load()
      }, 300)
    },
    goToPage(page) {
      this.page = page
      this.load()
    },
    open(_event, { item }) {
      this.$router.push({ name: 'rider', params: { id: String(item.id) } })
    },
    expiresSoon(item) {
      return daysUntil(item.license_expires_on) < 30
    },
    formatDate: date,
    formatDateTime: dateTime,
    formatRelative: relative,
    formatMobile: mobile,
  },
}
</script>
