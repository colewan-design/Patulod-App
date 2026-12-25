<template>
  <div>
    <h1 class="page-title">Accounts</h1>
    <p class="muted mb-6">Everyone who signed in, newest first. Open one to see their record or suspend them.</p>

    <v-card>
      <div class="d-flex flex-wrap align-center ga-4 px-4 pt-3">
        <v-tabs v-model="filter" color="black" density="comfortable" @update:model-value="reload">
          <v-tab v-for="tab in tabs" :key="tab.value" :value="tab.value" class="text-none">{{ tab.label }}</v-tab>
        </v-tabs>
        <v-spacer />
        <v-text-field
          v-model="search"
          :prepend-inner-icon="icons.search"
          placeholder="Name, email, mobile or account number"
          density="compact"
          hide-details
          clearable
          style="max-width: 340px"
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
        :no-data-text="search ? 'Nobody matches.' : 'Nobody here.'"
        @update:page="goToPage"
        @click:row="open"
      >
        <template #[`item.name`]="{ item }">
          <div class="font-weight-medium">{{ item.name || 'No name yet' }}</div>
          <div class="muted text-body-2">{{ item.email }}</div>
        </template>
        <template #[`item.mobile`]="{ item }">
          <span class="tabular text-no-wrap">{{ formatMobile(item.mobile) }}</span>
        </template>
        <template #[`item.roles`]="{ item }">
          <span class="text-no-wrap">{{ roleLabel(item.roles) }}</span>
        </template>
        <template #[`item.errands`]="{ item }">
          <div class="text-no-wrap">{{ item.errands_posted }} posted</div>
          <div v-if="item.rider" class="muted text-body-2 text-no-wrap">{{ item.errands_carried }} carried</div>
        </template>
        <template #[`item.reports`]="{ item }">
          <v-chip v-if="item.suspended_at" color="error" class="font-weight-bold">Suspended</v-chip>
          <v-chip v-else-if="item.reports_open" color="lime" class="text-black font-weight-bold">
            {{ item.reports_open }} open {{ item.reports_open === 1 ? 'report' : 'reports' }}
          </v-chip>
          <span v-else class="muted">{{ item.reports_received ? `${item.reports_received} closed` : 'None' }}</span>
        </template>
        <template #[`item.joined_at`]="{ item }">
          <span class="text-no-wrap">{{ formatRelative(item.joined_at) }}</span>
        </template>
      </v-data-table-server>
    </v-card>
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiMagnify } from '@mdi/js'
import { useUserStore } from '../stores/users'
import { useSnackbarStore } from '../stores/snackbar'
import { messageOf } from '../api/http'
import { mobile, relative, roleLabel } from '../utils/format'

const TABS = [
  { value: 'all', label: 'Everyone' },
  { value: 'customers', label: 'Customers' },
  { value: 'riders', label: 'Riders' },
  { value: 'reported', label: 'Open reports' },
  { value: 'suspended', label: 'Suspended' },
  { value: 'admins', label: 'Administrators' },
]

export default {
  name: 'UsersView',
  data() {
    const query = this.$route.query
    return {
      filter: TABS.some((t) => t.value === query.filter) ? query.filter : 'all',
      search: query.search ?? '',
      page: 1,
      timer: null,
      tabs: TABS,
      icons: { search: mdiMagnify },
      headers: [
        { title: 'Who', key: 'name', sortable: false },
        { title: 'Mobile', key: 'mobile', sortable: false },
        { title: 'Role', key: 'roles', sortable: false },
        { title: 'Errands', key: 'errands', sortable: false },
        { title: 'Reports', key: 'reports', sortable: false },
        { title: 'Joined', key: 'joined_at', sortable: false },
      ],
    }
  },
  computed: {
    ...mapState(useUserStore, ['items', 'total', 'loading']),
  },
  created() {
    this.load()
  },
  beforeUnmount() {
    clearTimeout(this.timer)
  },
  methods: {
    ...mapActions(useUserStore, ['fetchList']),
    async load() {
      this.$router.replace({ query: { filter: this.filter, ...(this.search ? { search: this.search } : {}) } })
      try {
        await this.fetchList({ filter: this.filter === 'all' ? '' : this.filter, search: this.search, page: this.page })
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      }
    },
    reload() {
      this.page = 1
      this.load()
    },
    searchSoon() {
      clearTimeout(this.timer)
      this.timer = setTimeout(this.reload, 300)
    },
    goToPage(page) {
      this.page = page
      this.load()
    },
    open(_event, { item }) {
      this.$router.push({ name: 'user', params: { id: String(item.id) } })
    },
    roleLabel,
    formatMobile: mobile,
    formatRelative: relative,
  },
}
</script>
