<template>
  <div>
    <v-btn variant="text" :prepend-icon="icons.back" class="mb-2 px-2" :to="{ name: 'reports', query: { status: report?.status ?? 'open' } }">
      Reports
    </v-btn>

    <v-skeleton-loader v-if="!report" type="article, table" />

    <template v-else>
      <div class="d-flex flex-wrap align-center ga-3 mb-2">
        <h1 class="page-title">{{ reasonLabel(report.reason) }}</h1>
        <report-status-chip :status="report.status" />
        <v-chip v-if="report.urgent && report.status === 'open'" color="error" class="font-weight-bold">Today</v-chip>
        <v-spacer />
        <template v-if="report.status === 'open'">
          <v-btn variant="outlined" size="large" @click="openClose('dismissed')">No action needed</v-btn>
          <v-btn color="primary" size="large" @click="openClose('resolved')">I acted on it</v-btn>
        </template>
      </div>
      <p class="muted mb-6">
        {{ report.reporter_role === 'customer' ? 'A customer about a rider' : 'A rider about the customer' }}, {{ formatDateTime(report.filed_at) }}<template v-if="report.status === 'open'">. Answer by {{ formatDateTime(report.answer_by) }}.</template>
      </p>

      <v-alert v-if="report.status !== 'open'" type="info" variant="tonal" class="mb-6" :title="closedTitle">{{ report.note }}</v-alert>

      <v-row>
        <v-col cols="12" md="5">
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">What they wrote</div>
            <p class="text-body-1 mt-2 details">{{ report.details || 'No details given.' }}</p>
          </v-card>

          <v-card v-for="person in people" :key="person.label" class="pa-5 mb-4">
            <div class="text-overline muted">{{ person.label }}</div>
            <div class="d-flex flex-wrap align-center ga-3 mt-1">
              <div>
                <div class="font-weight-bold">{{ person.user.name || '—' }}</div>
                <div class="muted text-body-2">{{ person.user.email }} · {{ formatMobile(person.user.mobile) }}</div>
              </div>
              <v-chip v-if="person.user.suspended" color="error" class="font-weight-bold">Suspended</v-chip>
              <v-spacer />
              <v-btn
                v-if="person.user.id === report.reported.id && !person.user.suspended"
                variant="outlined"
                @click="openWarn"
              >Warn</v-btn>
              <v-btn variant="outlined" :to="{ name: 'user', params: { id: String(person.user.id) } }">Account</v-btn>
            </div>
            <p v-if="person.user.confirmed_reports !== undefined" class="text-body-2 mt-3 mb-0" :class="person.user.review_suggested ? 'text-error font-weight-bold' : 'muted'">
              Confirmed reports in the last 90 days: {{ person.user.confirmed_reports }}. Warnings: {{ person.user.warnings }}.
              <template v-if="person.user.review_suggested">That's enough to suspend the account.</template>
            </p>
          </v-card>

          <v-card v-if="report.earlier.length" class="pa-5">
            <div class="text-overline muted">Other reports about them</div>
            <v-table density="compact" class="mt-2 clickable-rows">
              <tbody>
                <tr v-for="other in report.earlier" :key="other.id" @click="openReport(other.id)">
                  <td class="pl-0">{{ reasonLabel(other.reason) }}</td>
                  <td class="tabular">{{ other.code }}</td>
                  <td class="muted text-right pr-0">{{ formatRelative(other.filed_at) }}</td>
                </tr>
              </tbody>
            </v-table>
          </v-card>
        </v-col>

        <v-col cols="12" md="7">
          <v-card class="pa-5 mb-4">
            <div class="d-flex flex-wrap align-center ga-3">
              <div class="text-overline muted">The errand</div>
              <errand-status-chip :status="report.errand.status" />
              <v-spacer />
              <v-btn variant="outlined" :to="{ name: 'errand', params: { id: String(report.errand.id) } }">Open {{ report.errand.code }}</v-btn>
            </div>
            <p class="mt-3 details">{{ report.errand.description }}</p>
          </v-card>

          <v-card class="pa-5">
            <div class="text-overline muted">The conversation</div>
            <p v-if="!report.errand.message_count" class="muted mt-2">Nobody wrote a message on this errand.</p>
            <template v-else-if="!messages">
              <p class="mt-2 mb-4">
                {{ report.errand.message_count }} {{ report.errand.message_count === 1 ? 'message' : 'messages' }}. Conversations are
                private: read this one only if the report needs it. Opening it is recorded in the audit log.
              </p>
              <v-btn color="primary" :loading="loadingMessages" @click="readMessages">Read the conversation</v-btn>
            </template>
            <ol v-else class="messages mt-3">
              <li
                v-for="message in messages"
                :key="message.id"
                :class="['message', { 'message--reported': message.by !== report.reporter_role }]"
              >
                <div class="text-body-2">
                  <strong>{{ message.name }}</strong>
                  <span class="muted"> · {{ message.by }} · {{ formatDateTime(message.sent_at) }}</span>
                </div>
                <div class="details">{{ message.body }}</div>
              </li>
            </ol>
          </v-card>
        </v-col>
      </v-row>
    </template>

    <reason-dialog
      v-model="closeOpen"
      :title="outcome === 'resolved' ? 'What did you do about it?' : 'Why is no action needed?'"
      label="Note"
      color="primary"
      confirm-label="Close report"
      :max="1000"
      hint="Only administrators see this note. The person who reported hears that you looked into it, not what you wrote."
      :busy="closing"
      :error="closeError"
      @submit="close"
    />

    <warn-dialog v-if="report" v-model="warnOpen" :user-id="report.reported.id" @warned="fetchOne(id)" />
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiArrowLeft } from '@mdi/js'
import ErrandStatusChip from '../components/ErrandStatusChip.vue'
import ReasonDialog from '../components/ReasonDialog.vue'
import ReportStatusChip from '../components/ReportStatusChip.vue'
import WarnDialog from '../components/WarnDialog.vue'
import { useReportStore } from '../stores/reports'
import { useSnackbarStore } from '../stores/snackbar'
import { fieldErrors, messageOf } from '../api/http'
import { dateTime, mobile, relative, reportReason } from '../utils/format'

export default {
  name: 'ReportView',
  components: { ErrandStatusChip, ReasonDialog, ReportStatusChip, WarnDialog },
  props: {
    id: { type: String, required: true },
  },
  data() {
    return {
      warnOpen: false,
      closeOpen: false,
      closing: false,
      closeError: '',
      outcome: 'resolved',
      loadingMessages: false,
      icons: { back: mdiArrowLeft },
    }
  },
  computed: {
    ...mapState(useReportStore, { report: 'current', messages: 'messages' }),
    people() {
      return [
        { label: 'Reported', user: this.report.reported },
        { label: 'Reported by', user: this.report.reporter },
      ]
    },
    closedTitle() {
      const who = this.report.closed_by?.name || this.report.closed_by?.email || 'an administrator'
      return `Closed by ${who}, ${dateTime(this.report.closed_at)}`
    },
  },
  watch: {
    id: { immediate: true, handler: 'load' },
  },
  methods: {
    ...mapActions(useReportStore, ['fetchOne', 'fetchMessages']),
    async load() {
      useReportStore().$patch({ current: null, messages: null })
      try {
        await this.fetchOne(this.id)
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 404) this.$router.replace({ name: 'reports' })
      }
    },
    async readMessages() {
      this.loadingMessages = true
      try {
        await this.fetchMessages(this.id)
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      } finally {
        this.loadingMessages = false
      }
    },
    openWarn() {
      this.warnOpen = true
    },
    openClose(outcome) {
      this.outcome = outcome
      this.closeError = ''
      this.closeOpen = true
    },
    async close(note) {
      this.closing = true
      this.closeError = ''
      try {
        await useReportStore().close(this.id, this.outcome, note)
        this.closeOpen = false
        useSnackbarStore().show('Closed. The person who reported has been told.')
      } catch (error) {
        const fields = fieldErrors(error)
        if (fields.note) this.closeError = fields.note
        else useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 409) {
          this.closeOpen = false
          await this.fetchOne(this.id).catch(() => {})
        }
      } finally {
        this.closing = false
      }
    },
    openReport(id) {
      this.$router.push({ name: 'report', params: { id: String(id) } })
    },
    reasonLabel(reason) {
      return reportReason[reason] ?? reason
    },
    formatDateTime: dateTime,
    formatMobile: mobile,
    formatRelative: relative,
  },
}
</script>

<style scoped>
.details {
  white-space: pre-line;
  overflow-wrap: anywhere;
}
.messages {
  list-style: none;
  padding: 0;
  max-height: 60vh;
  overflow-y: auto;
}
.message {
  padding: 10px 14px;
  border-radius: 12px;
  border: 1px solid var(--patulod-line);
}
.message + .message {
  margin-top: 8px;
}
/* The reported person's words, the ones to check. */
.message--reported {
  background: var(--patulod-mist);
}
</style>
