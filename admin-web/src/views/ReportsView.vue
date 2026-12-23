<template>
  <div>
    <h1 class="page-title">Reports</h1>
    <p class="muted mb-6">
      What customers and riders told us about each other. Safety and harassment come first and need an answer the same day;
      the rest, oldest first, within three days. The person reported isn't told.
    </p>

    <v-card>
      <div class="px-4 pt-3">
        <v-tabs v-model="status" color="black" density="comfortable" @update:model-value="changeTab">
          <v-tab v-for="tab in tabs" :key="tab.value" :value="tab.value" class="text-none">{{ tab.label }}</v-tab>
        </v-tabs>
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
        :no-data-text="status === 'open' ? 'No open reports.' : 'None yet.'"
        @update:page="goToPage"
        @click:row="open"
      >
        <template #[`item.reason`]="{ item }">
          <div class="font-weight-medium">
            {{ reasonLabel(item.reason) }}
            <v-chip v-if="item.urgent && item.status === 'open'" color="error" size="small" class="font-weight-bold ml-1">Today</v-chip>
          </div>
          <div class="muted text-body-2 clamp">{{ item.details || 'No details given.' }}</div>
        </template>
        <template #[`item.reported`]="{ item }">
          <div>{{ item.reported.name || item.reported.email }}</div>
          <div class="muted text-body-2">{{ item.reporter_role === 'customer' ? 'The rider' : 'The customer' }}</div>
        </template>
        <template #[`item.reporter`]="{ item }">
          <div>{{ item.reporter.name || item.reporter.email }}</div>
          <div class="muted text-body-2">{{ item.reporter_role === 'customer' ? 'The customer' : 'A rider' }}</div>
        </template>
        <template #[`item.errand`]="{ item }">
          <span class="tabular">{{ item.errand.code }}</span>
        </template>
        <template #[`item.status`]="{ item }">
          <report-status-chip :status="item.status" />
        </template>
        <template #[`item.filed_at`]="{ item }">
          <div class="text-no-wrap">{{ formatRelative(item.filed_at) }}</div>
          <div v-if="isLate(item)" class="text-error text-body-2 text-no-wrap">Answer overdue</div>
          <div v-else class="muted text-body-2 text-no-wrap">{{ formatDateTime(item.filed_at) }}</div>
        </template>
      </v-data-table-server>
    </v-card>
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import ReportStatusChip from '../components/ReportStatusChip.vue'
import { useReportStore } from '../stores/reports'
import { useSnackbarStore } from '../stores/snackbar'
import { messageOf } from '../api/http'
import { dateTime, relative, reportReason } from '../utils/format'

const TABS = [
  { value: 'open', label: 'Open' },
  { value: 'resolved', label: 'Acted on' },
  { value: 'dismissed', label: 'No action needed' },
  { value: 'all', label: 'All' },
]

export default {
  name: 'ReportsView',
  components: { ReportStatusChip },
  data() {
    return {
      status: TABS.some((t) => t.value === this.$route.query.status) ? this.$route.query.status : 'open',
      page: 1,
      tabs: TABS,
      headers: [
        { title: 'What', key: 'reason', sortable: false },
        { title: 'About', key: 'reported', sortable: false },
        { title: 'From', key: 'reporter', sortable: false },
        { title: 'Errand', key: 'errand', sortable: false },
        { title: 'Status', key: 'status', sortable: false },
        { title: 'Sent', key: 'filed_at', sortable: false },
      ],
    }
  },
  computed: {
    ...mapState(useReportStore, ['items', 'total', 'loading']),
  },
  created() {
    this.load()
  },
  methods: {
    ...mapActions(useReportStore, ['fetchList']),
    async load() {
      this.$router.replace({ query: { status: this.status } })
      try {
        await this.fetchList({ status: this.status === 'all' ? '' : this.status, page: this.page })
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      }
    },
    changeTab() {
      this.page = 1
      this.load()
    },
    goToPage(page) {
      this.page = page
      this.load()
    },
    open(_event, { item }) {
      this.$router.push({ name: 'report', params: { id: String(item.id) } })
    },
    isLate(item) {
      return item.status === 'open' && new Date(item.answer_by) < new Date()
    },
    reasonLabel(reason) {
      return reportReason[reason] ?? reason
    },
    formatDateTime: dateTime,
    formatRelative: relative,
  },
}
</script>

<style scoped>
.clamp {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
  max-width: 340px;
}
</style>
