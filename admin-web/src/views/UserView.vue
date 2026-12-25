<template>
  <div>
    <v-btn variant="text" :prepend-icon="icons.back" class="mb-2 px-2" :to="{ name: 'users' }">Accounts</v-btn>

    <v-skeleton-loader v-if="!user" type="article, table" />

    <template v-else>
      <div class="d-flex flex-wrap align-center ga-3 mb-6">
        <h1 class="page-title">{{ user.name || user.email }}</h1>
        <v-chip v-if="user.suspended_at" color="error" class="font-weight-bold">Suspended</v-chip>
        <span class="muted">{{ roleLabel(user.roles) }}</span>
        <v-spacer />
        <v-btn v-if="user.suspended_at" color="primary" size="large" :loading="busy" @click="reinstate">Let them back in</v-btn>
        <template v-else>
          <v-btn variant="outlined" size="large" @click="warnOpen = true">Warn</v-btn>
          <v-btn v-if="!isAdmin" variant="outlined" color="error" size="large" @click="openSuspend">Suspend account</v-btn>
        </template>
      </div>

      <v-alert v-if="user.suspended_at" type="error" variant="tonal" class="mb-6" :title="`Suspended ${formatDateTime(user.suspended_at)}`">
        {{ user.suspension_reason }}
      </v-alert>
      <v-alert v-else-if="user.review_suggested" type="warning" variant="tonal" class="mb-6" :title="`${user.reports_confirmed} confirmed reports in 90 days`">
        Under our rules that's enough to suspend the account. Read them first.
      </v-alert>

      <v-row>
        <v-col cols="12" md="5">
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">Account</div>
            <dl class="facts">
              <dt>Account number</dt><dd class="tabular">{{ user.id }}</dd>
              <dt>Email</dt><dd>{{ user.email }}</dd>
              <dt>Mobile</dt><dd class="tabular">{{ formatMobile(user.mobile) }}</dd>
              <dt>Joined</dt><dd>{{ formatDateTime(user.joined_at) }}</dd>
            </dl>
          </v-card>

          <v-card v-if="user.rider" class="pa-5 mb-4">
            <div class="d-flex align-center">
              <div class="text-overline muted">As a rider</div>
              <v-spacer />
              <v-btn variant="outlined" size="small" :to="{ name: 'rider', params: { id: String(user.rider.profile_id) } }">Application</v-btn>
            </div>
            <dl class="facts">
              <dt>Status</dt><dd><rider-status-chip :status="user.rider.status" /></dd>
              <dt>Rating</dt>
              <dd class="tabular">{{ user.rider.rating_count ? `${user.rider.rating} ★ from ${user.rider.rating_count}` : 'Not rated yet' }}</dd>
            </dl>
          </v-card>

          <v-card class="pa-5">
            <div class="text-overline muted">Record</div>
            <dl class="facts">
              <dt>Errands posted</dt><dd class="tabular">{{ user.errands_posted }}</dd>
              <dt>Errands carried</dt><dd class="tabular">{{ user.errands_carried }}</dd>
              <dt>Unfinished now</dt><dd class="tabular">{{ user.errands_unfinished }}</dd>
              <dt>Reports about them</dt><dd class="tabular">{{ user.reports_received }}</dd>
              <dt>Confirmed, last 90 days</dt><dd class="tabular">{{ user.reports_confirmed }}</dd>
              <dt>Warnings</dt><dd class="tabular">{{ user.warnings_count }}</dd>
              <dt>Reports they sent</dt><dd class="tabular">{{ user.reports_filed }}</dd>
            </dl>
          </v-card>
        </v-col>

        <v-col cols="12" md="7">
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">Reports about them</div>
            <p v-if="!user.reports.length" class="muted mt-2">None.</p>
            <v-table v-else class="mt-2 clickable-rows">
              <tbody>
                <tr v-for="report in user.reports" :key="report.id" @click="go('report', report.id)">
                  <td class="pl-0">{{ reasonLabel(report.reason) }}</td>
                  <td class="tabular">{{ report.code }}</td>
                  <td><report-status-chip :status="report.status" /></td>
                  <td class="muted text-right text-no-wrap pr-0">{{ formatRelative(report.filed_at) }}</td>
                </tr>
              </tbody>
            </v-table>
          </v-card>

          <v-card v-if="user.warnings.length" class="pa-5 mb-4">
            <div class="text-overline muted">Warnings</div>
            <div v-for="warning in user.warnings" :key="warning.id" class="mt-2">
              <div class="muted text-body-2">{{ formatDateTime(warning.at) }}</div>
              <div>{{ warning.reason }}</div>
            </div>
          </v-card>

          <v-card class="pa-5">
            <div class="text-overline muted">Latest errands</div>
            <p v-if="!user.recent_errands.length" class="muted mt-2">None yet.</p>
            <v-table v-else class="mt-2 clickable-rows">
              <tbody>
                <tr v-for="errand in user.recent_errands" :key="errand.id" @click="go('errand', errand.id)">
                  <td class="tabular pl-0">{{ errand.code }}</td>
                  <td>{{ categoryLabel(errand.category) }}, as {{ errand.as === 'customer' ? 'the customer' : 'the rider' }}</td>
                  <td><errand-status-chip :status="errand.status" /></td>
                  <td class="muted text-right text-no-wrap pr-0">{{ formatRelative(errand.posted_at) }}</td>
                </tr>
              </tbody>
            </v-table>
          </v-card>
        </v-col>
      </v-row>
    </template>

    <reason-dialog
      v-model="suspendOpen"
      title="Suspend this account"
      confirm-label="Suspend account"
      :hint="suspendHint"
      :busy="busy"
      :error="suspendError"
      @submit="suspend"
    />

    <warn-dialog v-if="user" v-model="warnOpen" :user-id="user.id" />
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiArrowLeft } from '@mdi/js'
import ErrandStatusChip from '../components/ErrandStatusChip.vue'
import ReasonDialog from '../components/ReasonDialog.vue'
import ReportStatusChip from '../components/ReportStatusChip.vue'
import RiderStatusChip from '../components/RiderStatusChip.vue'
import WarnDialog from '../components/WarnDialog.vue'
import { useUserStore } from '../stores/users'
import { useSnackbarStore } from '../stores/snackbar'
import { fieldErrors, messageOf } from '../api/http'
import { dateTime, errandCategory, mobile, relative, reportReason, roleLabel } from '../utils/format'

export default {
  name: 'UserView',
  components: { ErrandStatusChip, ReasonDialog, ReportStatusChip, RiderStatusChip, WarnDialog },
  props: {
    id: { type: String, required: true },
  },
  data() {
    return {
      busy: false,
      warnOpen: false,
      suspendOpen: false,
      suspendError: '',
      icons: { back: mdiArrowLeft },
    }
  },
  computed: {
    ...mapState(useUserStore, { user: 'current' }),
    isAdmin() {
      return this.user.roles.includes('admin')
    },
    suspendHint() {
      const unfinished = this.user?.errands_unfinished ?? 0
      const errands = unfinished === 0 ? '' : ` ${unfinished} unfinished ${unfinished === 1 ? 'errand' : 'errands'} will be called off.`
      return `They are signed out everywhere and see this reason when they try to sign in, so write it to them.${errands}`
    },
  },
  watch: {
    id: { immediate: true, handler: 'load' },
  },
  methods: {
    ...mapActions(useUserStore, ['fetchOne']),
    async load() {
      useUserStore().current = null
      try {
        await this.fetchOne(this.id)
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 404) this.$router.replace({ name: 'users' })
      }
    },
    openSuspend() {
      this.suspendError = ''
      this.suspendOpen = true
    },
    async suspend(reason) {
      this.busy = true
      this.suspendError = ''
      try {
        await useUserStore().suspend(this.id, reason)
        this.suspendOpen = false
        useSnackbarStore().show("Suspended. They are signed out and can't sign in.")
      } catch (error) {
        const fields = fieldErrors(error)
        if (fields.reason) {
          this.suspendError = fields.reason
        } else {
          this.suspendOpen = false
          useSnackbarStore().error(messageOf(error))
          await this.fetchOne(this.id).catch(() => {})
        }
      } finally {
        this.busy = false
      }
    },
    async reinstate() {
      this.busy = true
      try {
        await useUserStore().reinstate(this.id)
        useSnackbarStore().show('They can sign in again.')
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
        await this.fetchOne(this.id).catch(() => {})
      } finally {
        this.busy = false
      }
    },
    go(name, id) {
      this.$router.push({ name, params: { id: String(id) } })
    },
    reasonLabel(reason) {
      return reportReason[reason] ?? reason
    },
    categoryLabel(category) {
      return errandCategory[category] ?? category
    },
    roleLabel,
    formatDateTime: dateTime,
    formatMobile: mobile,
    formatRelative: relative,
  },
}
</script>

<style scoped>
.facts {
  display: grid;
  grid-template-columns: max-content 1fr;
  gap: 8px 16px;
  margin-top: 8px;
}
.facts dt {
  color: var(--patulod-muted);
}
.facts dd {
  margin: 0;
  overflow-wrap: anywhere;
}
</style>
