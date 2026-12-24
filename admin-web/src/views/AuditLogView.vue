<template>
  <div>
    <h1 class="page-title">Audit log</h1>
    <p class="muted mb-6">Every decision about a person, an errand or a report, every look at private photos and conversations, every change to an area. Newest first; nothing here can be edited.</p>

    <v-card>
      <v-data-table-server
        :headers="headers"
        :items="items"
        :items-length="total"
        :loading="loading"
        :page="page"
        :items-per-page="30"
        :items-per-page-options="[30]"
        no-data-text="Nothing recorded yet."
        @update:page="load"
      >
        <template #[`item.created_at`]="{ item }">
          <span class="text-no-wrap">{{ formatDateTime(item.created_at) }}</span>
        </template>
        <template #[`item.admin`]="{ item }">
          <span class="text-no-wrap">{{ item.admin?.name || item.admin?.email || 'Removed account' }}</span>
        </template>
        <template #[`item.action`]="{ item }">
          <span class="font-weight-medium">{{ describe(item) }}</span>
        </template>
        <template #[`item.subject`]="{ item }">
          <router-link
            v-if="item.subject_type === 'RiderProfile'"
            class="text-no-wrap text-black"
            :to="{ name: 'rider', params: { id: String(item.subject_id) } }"
          >Application #{{ item.subject_id }}</router-link>
          <router-link v-else-if="item.subject_type === 'ServiceArea'" class="text-no-wrap text-black" :to="{ name: 'service-areas' }">
            Service area #{{ item.subject_id }}
          </router-link>
          <router-link v-else-if="links[item.subject_type]" class="text-no-wrap text-black" :to="linkTo(item)">
            {{ links[item.subject_type].label }} #{{ item.subject_id }}
          </router-link>
          <span v-else class="muted">—</span>
        </template>
        <template #[`item.reason`]="{ item }">
          <span class="muted">{{ item.reason || '' }}</span>
        </template>
      </v-data-table-server>
    </v-card>
  </div>
</template>

<script>
import http, { messageOf } from '../api/http'
import { useSnackbarStore } from '../stores/snackbar'
import { dateTime } from '../utils/format'

const ACTIONS = {
  'admin.signed_in': 'Signed in',
  'rider.approved': 'Approved a rider',
  'rider.rejected': 'Rejected an application',
  'rider.suspended': 'Suspended a rider',
  'rider.reinstated': 'Reinstated a rider',
  'rider.license_renewed': 'Approved a renewed license',
  'rider.license_refused': 'Turned down a renewed license',
  'service_area.updated': 'Changed a service area',
  'errand.cancelled': 'Cancelled an errand',
  'user.suspended': 'Suspended an account',
  'user.warned': 'Warned a person',
  'user.reinstated': 'Let an account back in',
  'report.resolved': 'Closed a report: acted on it',
  'report.dismissed': 'Closed a report: no action needed',
  'report.conversation_viewed': 'Read a reported conversation',
}

/** Where a row's subject opens, by its type. */
const LINKS = {
  Errand: { label: 'Errand', name: 'errand' },
  User: { label: 'Account', name: 'user' },
  Report: { label: 'Report', name: 'report' },
}

const ERRAND_PHOTOS = { reference: 'reference', pickup: 'proof-of-pickup', completion: 'proof-of-completion' }

const DOCUMENTS = { license_photo: "driver's license", orcr_photo: 'OR/CR', selfie: 'selfie', owner_authorization: "owner's authorization", license_renewal: 'renewed license' }

export default {
  name: 'AuditLogView',
  data() {
    return {
      items: [],
      total: 0,
      page: 1,
      loading: false,
      links: LINKS,
      headers: [
        { title: 'When', key: 'created_at', sortable: false },
        { title: 'Administrator', key: 'admin', sortable: false },
        { title: 'What', key: 'action', sortable: false },
        { title: 'On', key: 'subject', sortable: false },
        { title: 'Reason', key: 'reason', sortable: false },
      ],
    }
  },
  created() {
    this.load(1)
  },
  methods: {
    async load(page) {
      this.page = page
      this.loading = true
      try {
        const { data } = await http.get('/audit-logs', { params: { page } })
        this.items = data.data
        this.total = data.meta.total
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      } finally {
        this.loading = false
      }
    },
    linkTo(item) {
      return { name: LINKS[item.subject_type].name, params: { id: String(item.subject_id) } }
    },
    describe(item) {
      if (item.action === 'errand_photo.viewed') return `Viewed a ${ERRAND_PHOTOS[item.meta?.kind] ?? 'errand'} photo`
      if (item.action === 'rider_document.viewed') return `Viewed the ${DOCUMENTS[item.meta?.document] ?? 'document'} photo`
      if (item.action === 'service_area.updated' && item.meta?.changed?.length === 1 && item.meta.changed[0] === 'enabled') {
        return item.meta.enabled ? 'Switched an area on' : 'Switched an area off'
      }
      return ACTIONS[item.action] ?? item.action
    },
    formatDateTime: dateTime,
  },
}
</script>
