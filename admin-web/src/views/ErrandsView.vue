<template>
  <div>
    <h1 class="page-title">Errands</h1>
    <p class="muted mb-6">
      Find an errand by its code, the customer or rider, or what it asks for. Open one to read it or call it off.
    </p>

    <v-card>
      <div class="d-flex flex-wrap align-center ga-4 px-4 pt-3">
        <v-tabs v-model="status" color="black" density="comfortable" @update:model-value="changeTab">
          <v-tab v-for="tab in tabs" :key="tab.value" :value="tab.value" class="text-none">
            {{ tab.label }}
            <v-chip v-if="tab.value === 'cancellations' && reviewCount" color="lime" size="small" class="ml-2 font-weight-bold">
              {{ reviewCount }}
            </v-chip>
          </v-tab>
        </v-tabs>
        <v-spacer />
        <template v-if="status !== 'cancellations'">
          <v-select
            v-model="category"
            :items="categories"
            density="compact"
            hide-details
            style="max-width: 170px"
            @update:model-value="changeFilter"
          />
          <v-text-field
            v-model="search"
            :prepend-inner-icon="icons.search"
            placeholder="Code, name, email or text"
            density="compact"
            hide-details
            clearable
            style="max-width: 280px"
            @update:model-value="searchSoon"
          />
        </template>
      </div>
      <v-divider class="mt-3" />

      <template v-if="status === 'cancellations'">
        <div class="pa-4">
          <p class="text-body-2 mb-4">
            Accounts that called off {{ reviews?.review_after ?? 3 }} or more errands in the last {{ reviews?.window_days ?? 30 }} days:
            riders cancelling an errand they carried, customers cancelling after choosing a rider. Nothing happens to
            them automatically. Read the reasons; suspend a rider from their page if it's warranted.
          </p>
          <v-skeleton-loader v-if="!reviews" type="table-row@3" />
          <p v-else-if="!reviews.accounts.length" class="muted">Nobody has cancelled that often lately.</p>
          <v-card v-for="account in reviews?.accounts ?? []" :key="`${account.as}-${account.user.id}`" variant="outlined" class="pa-4 mb-3">
            <div class="d-flex flex-wrap align-center ga-3">
              <div>
                <div class="font-weight-bold">{{ account.user.name || account.user.email }}</div>
                <div class="muted text-body-2">{{ account.user.email }} · as a {{ account.as }}</div>
              </div>
              <v-spacer />
              <div class="text-h6 font-weight-bold tabular">{{ account.cancellations }} cancelled</div>
              <v-btn
                v-if="account.rider_profile_id"
                variant="outlined"
                :to="{ name: 'rider', params: { id: String(account.rider_profile_id) } }"
              >
                Rider page
              </v-btn>
            </div>
            <v-table density="compact" class="mt-3">
              <tbody>
                <tr v-for="item in account.recent" :key="item.errand_id" class="clickable" @click="openErrand(item.errand_id)">
                  <td class="tabular" style="width: 110px">{{ item.code }}</td>
                  <td>{{ item.reason || '—' }}</td>
                  <td class="muted text-right" style="width: 200px">{{ formatDateTime(item.at) }}</td>
                </tr>
              </tbody>
            </v-table>
          </v-card>
        </div>
      </template>

      <v-data-table-server
        v-else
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
        <template #[`item.code`]="{ item }">
          <div class="font-weight-medium tabular">{{ item.code }}</div>
          <div class="muted text-body-2">{{ categoryLabel(item.category) }}</div>
        </template>
        <template #[`item.description`]="{ item }">
          <div class="clamp">{{ item.description }}</div>
          <div class="muted text-body-2">{{ item.pickup.area }} → {{ item.dropoff.area }}</div>
        </template>
        <template #[`item.people`]="{ item }">
          <div>{{ item.customer?.name || item.customer?.email }}</div>
          <div class="muted text-body-2">{{ item.rider ? `Rider: ${item.rider.name}` : `${item.offer_count} ${item.offer_count === 1 ? 'offer' : 'offers'}` }}</div>
        </template>
        <template #[`item.status`]="{ item }">
          <errand-status-chip :status="item.status" />
        </template>
        <template #[`item.posted_at`]="{ item }">
          <div>{{ formatRelative(item.posted_at) }}</div>
          <div class="muted text-body-2">{{ formatDateTime(item.posted_at) }}</div>
        </template>
      </v-data-table-server>
    </v-card>
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiMagnify } from '@mdi/js'
import ErrandStatusChip from '../components/ErrandStatusChip.vue'
import { useErrandStore } from '../stores/errands'
import { useSnackbarStore } from '../stores/snackbar'
import { messageOf } from '../api/http'
import { dateTime, errandCategory, relative } from '../utils/format'

const TABS = [
  { value: 'active', label: 'Going' },
  { value: 'open', label: 'Open' },
  { value: 'in_progress', label: 'With a rider' },
  { value: 'completed', label: 'Done' },
  { value: 'cancelled', label: 'Cancelled' },
  { value: 'expired', label: 'Expired' },
  { value: 'all', label: 'All' },
  { value: 'cancellations', label: 'Frequent cancellations' },
]

export default {
  name: 'ErrandsView',
  components: { ErrandStatusChip },
  data() {
    const query = this.$route.query
    return {
      status: TABS.some((t) => t.value === query.status) ? query.status : 'active',
      category: query.category ?? '',
      search: query.search ?? '',
      page: 1,
      timer: null,
      tabs: TABS,
      icons: { search: mdiMagnify },
      categories: [{ title: 'Every category', value: '' }, ...Object.entries(errandCategory).map(([value, title]) => ({ title, value }))],
      headers: [
        { title: 'Errand', key: 'code', sortable: false },
        { title: 'What', key: 'description', sortable: false },
        { title: 'People', key: 'people', sortable: false },
        { title: 'Status', key: 'status', sortable: false },
        { title: 'Posted', key: 'posted_at', sortable: false },
      ],
    }
  },
  computed: {
    ...mapState(useErrandStore, ['items', 'total', 'loading', 'reviews']),
    reviewCount() {
      return this.reviews?.accounts.length ?? 0
    },
    emptyText() {
      return this.search || this.category ? 'No errands match.' : 'None right now.'
    },
  },
  created() {
    this.load()
    this.fetchCancellationReviews().catch(() => {})
  },
  beforeUnmount() {
    clearTimeout(this.timer)
  },
  methods: {
    ...mapActions(useErrandStore, ['fetchList', 'fetchCancellationReviews']),
    async load() {
      const query = { status: this.status, ...(this.category ? { category: this.category } : {}), ...(this.search ? { search: this.search } : {}) }
      this.$router.replace({ query })
      try {
        if (this.status === 'cancellations') {
          await this.fetchCancellationReviews()
        } else {
          await this.fetchList({ status: this.status === 'all' ? '' : this.status, category: this.category, search: this.search, page: this.page })
        }
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      }
    },
    changeTab() {
      this.page = 1
      this.load()
    },
    changeFilter() {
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
      this.openErrand(item.id)
    },
    openErrand(id) {
      this.$router.push({ name: 'errand', params: { id: String(id) } })
    },
    categoryLabel(value) {
      return errandCategory[value] ?? value
    },
    formatDateTime: dateTime,
    formatRelative: relative,
  },
}
</script>

<style scoped>
.clamp {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  max-width: 360px;
}
.clickable {
  cursor: pointer;
}
</style>
