<template>
  <div>
    <v-btn variant="text" :prepend-icon="icons.back" class="mb-2 px-2" :to="{ name: 'riders', query: { status: app?.renewal ? 'renewals' : app?.status ?? 'pending' } }">
      Riders
    </v-btn>

    <v-skeleton-loader v-if="!app" type="article, image" />

    <template v-else>
      <div class="d-flex flex-wrap align-center ga-3 mb-6">
        <h1 class="page-title">{{ app.applicant.name }}</h1>
        <rider-status-chip :status="app.status" />
        <v-spacer />
        <template v-if="app.status === 'pending'">
          <v-btn variant="outlined" color="error" size="large" @click="openReason('reject')">Reject</v-btn>
          <v-btn color="primary" size="large" :loading="busy === 'approve'" @click="openApprove">Approve rider</v-btn>
        </template>
        <v-btn v-else-if="app.status === 'approved'" variant="outlined" color="error" size="large" @click="openReason('suspend')">
          Suspend
        </v-btn>
        <v-btn v-else-if="app.status === 'suspended'" color="primary" size="large" :loading="busy === 'reinstate'" @click="decide('reinstate')">
          Reinstate
        </v-btn>
      </div>

      <v-alert v-if="app.review_note" :type="app.status === 'approved' ? 'info' : 'error'" variant="tonal" class="mb-6" :title="noteTitle">
        {{ app.review_note }}
      </v-alert>

      <v-card v-if="app.renewal && app.status === 'approved'" color="lime" class="pa-5 mb-6 d-flex align-center flex-wrap ga-4">
        <div style="flex: 1 1 320px">
          <div class="text-h6 font-weight-bold">Renewed license to check</div>
          <div class="text-body-1">
            New expiry date: <strong>{{ formatDate(app.renewal.license_expires_on) }}</strong>. Sent {{ formatDateTime(app.renewal.submitted_at) }}.
          </div>
          <div class="text-body-2">Compare its photo with the old license: the same person and number, the new date, and still professional.</div>
        </div>
        <v-btn variant="outlined" color="black" size="large" @click="openReason('renewal/reject')">Turn down</v-btn>
        <v-btn color="black" size="large" :loading="busy === 'renewal/approve'" @click="decide('renewal/approve')">Approve license</v-btn>
      </v-card>

      <v-row>
        <v-col cols="12" md="4">
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">Applicant</div>
            <dl class="facts">
              <dt>Email</dt><dd>{{ app.applicant.email }}</dd>
              <dt>Mobile</dt><dd class="tabular">{{ formatMobile(app.applicant.mobile) }}</dd>
              <dt>18 or older</dt><dd>{{ app.adult_confirmed_at ? 'They say so' : 'Not asked' }}</dd>
              <dt>Submitted</dt><dd>{{ formatDateTime(app.submitted_at) }}</dd>
            </dl>
          </v-card>
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">License and vehicle</div>
            <dl class="facts">
              <dt>License no.</dt><dd class="tabular">{{ app.license_number }}</dd>
              <dt>Expires</dt>
              <dd :class="{ 'text-error font-weight-bold': expiryDays < 30 }">
                {{ formatDate(app.license_expires_on) }}
                <span v-if="app.license_expired"> (expired: no new errands)</span>
                <span v-else-if="expiryDays < 30"> (in {{ expiryDays }} days)</span>
              </dd>
              <dt>Vehicle</dt><dd class="text-capitalize">{{ app.vehicle_type }}</dd>
              <dt>Make and model</dt><dd>{{ app.vehicle_model || 'Not given (applied before it was asked)' }}</dd>
              <dt>Year</dt><dd class="tabular">{{ app.vehicle_year || 'Not given' }}</dd>
              <dt>Colour</dt><dd>{{ app.vehicle_color || 'Not given' }}</dd>
              <dt>Owner</dt><dd>{{ ownerLabel }}</dd>
              <dt>Plate</dt><dd class="tabular">{{ app.plate_number }}</dd>
            </dl>
          </v-card>
          <v-card v-if="app.reviewed_at" class="pa-5">
            <div class="text-overline muted">Last decision</div>
            <dl class="facts">
              <dt>By</dt><dd>{{ app.reviewer?.name || app.reviewer?.email || '—' }}</dd>
              <dt>On</dt><dd>{{ formatDateTime(app.reviewed_at) }}</dd>
            </dl>
          </v-card>
        </v-col>

        <v-col cols="12" md="8">
          <v-card class="pa-5">
            <div class="d-flex align-center mb-3">
              <div class="text-overline muted">Photos</div>
              <v-spacer />
              <span class="text-caption muted">Each view is recorded in the audit log.</span>
            </div>
            <p v-if="app.status === 'pending'" class="text-body-2 mb-4">
              Check the selfie against the license photo, the name on the license against the applicant, and the plate on the OR/CR.
            </p>
            <v-row dense>
              <v-col v-for="doc in app.documents" :key="doc.id" cols="4">
                <button class="doc" type="button" :aria-label="`Open ${doc.label} photo`" @click="viewing = doc">
                  <!-- Letterboxed, never cropped: a reviewer must see the whole document. -->
                  <v-img :src="doc.url" :alt="doc.label" aspect-ratio="0.8" class="rounded-lg doc-thumb" @error="refreshLinks" />
                  <span class="doc-label">{{ doc.label }}</span>
                </button>
              </v-col>
            </v-row>
          </v-card>
        </v-col>
      </v-row>
    </template>

    <v-dialog :model-value="!!viewing" max-width="960" @update:model-value="viewing = null">
      <v-card v-if="viewing" class="pa-3">
        <div class="d-flex align-center px-2 pb-2">
          <strong>{{ viewing.label }}</strong>
          <v-spacer />
          <v-btn :icon="icons.close" variant="text" aria-label="Close" @click="viewing = null" />
        </div>
        <v-img :src="viewing.url" :alt="viewing.label" max-height="78vh" contain />
      </v-card>
    </v-dialog>

    <v-dialog v-model="confirmApprove" max-width="460">
      <v-card class="pa-2">
        <v-card-title class="text-h6 font-weight-bold">Approve {{ app?.applicant.name }}?</v-card-title>
        <v-card-text class="text-body-1">
          <p class="mb-2">Tick each one once you've checked it on the photos. The audit log keeps this list.</p>
          <v-checkbox v-for="check in checks" :key="check.key" v-model="checked" :value="check.key" :label="check.label" color="black" density="compact" hide-details />
          <p class="muted mt-4 mb-0">They can go online and take errands as soon as their app refreshes.</p>
        </v-card-text>
        <v-card-actions class="px-4 pb-4">
          <v-spacer />
          <v-btn variant="text" @click="confirmApprove = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="busy === 'approve'" :disabled="checked.length < checks.length" @click="decide('approve')">Approve</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>

    <reason-dialog
      v-model="reasonOpen"
      :title="reasonCopy.title"
      :confirm-label="reasonCopy.confirm"
      :hint="reasonCopy.hint"
      :busy="busy === reasonAction"
      :error="reasonError"
      @submit="decide(reasonAction, $event)"
    />
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiArrowLeft, mdiClose } from '@mdi/js'
import RiderStatusChip from '../components/RiderStatusChip.vue'
import ReasonDialog from '../components/ReasonDialog.vue'
import { useRiderStore } from '../stores/riders'
import { useSnackbarStore } from '../stores/snackbar'
import { fieldErrors, messageOf } from '../api/http'
import { date, dateTime, daysUntil, mobile } from '../utils/format'

const DONE = {
  approve: 'Approved. They are a rider now.',
  reject: 'Rejected. The applicant has been told why.',
  suspend: 'Suspended. They no longer have rider access.',
  reinstate: 'Reinstated. Rider access is back.',
  'renewal/approve': 'License updated. The rider has been told.',
  'renewal/reject': 'Turned down. The rider has been told why.',
}

const REASONS = {
  reject: {
    title: 'Reject this application',
    confirm: 'Reject',
    hint: 'The applicant sees this in their app and can apply again, so say what to fix.',
  },
  suspend: {
    title: 'Suspend this rider',
    confirm: 'Suspend',
    hint: 'The rider sees this in their app. They lose rider access until reinstated.',
  },
  'renewal/reject': {
    title: 'Turn down this license',
    confirm: 'Turn down',
    hint: 'The rider sees this in their app and can send another photo, so say what to fix.',
  },
}

export default {
  name: 'RiderApplicationView',
  components: { RiderStatusChip, ReasonDialog },
  props: {
    id: { type: String, required: true },
  },
  data() {
    return {
      busy: null,
      viewing: null,
      confirmApprove: false,
      checked: [],
      reasonOpen: false,
      reasonAction: 'reject',
      reasonError: '',
      refreshedAt: 0,
      icons: { back: mdiArrowLeft, close: mdiClose },
    }
  },
  computed: {
    ...mapState(useRiderStore, { app: 'current' }),
    expiryDays() {
      return daysUntil(this.app.license_expires_on)
    },
    ownerLabel() {
      if (this.app.owns_motorcycle === null) return 'Not asked'
      return this.app.owns_motorcycle ? 'Registered to them' : 'Someone else, with authorization'
    },
    /** The keys match the server's list (ApproveRiderRequest), which refuses an approval without all of them. */
    checks() {
      return [
        { key: 'age', label: 'Born 18 or more years ago' },
        { key: 'licence', label: "Professional driver's license that covers motorcycles" },
        { key: 'expiry', label: "License hasn't expired" },
        { key: 'orcr', label: 'OR/CR is current and shows this plate' },
        ...(this.app?.owns_motorcycle === false
          ? [{ key: 'owner_authorization', label: 'Authorization is signed by the owner named on the OR/CR' }]
          : []),
      ]
    },
    reasonCopy() {
      return REASONS[this.reasonAction]
    },
    noteTitle() {
      return { rejected: 'Why it was rejected', suspended: 'Why they were suspended' }[this.app.status] ?? 'Note'
    },
  },
  watch: {
    id: { immediate: true, handler: 'load' },
  },
  methods: {
    ...mapActions(useRiderStore, ['fetchOne', 'decide']),
    async load() {
      useRiderStore().current = null
      try {
        await this.fetchOne(this.id)
        this.refreshedAt = Date.now()
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 404) this.$router.replace({ name: 'riders' })
      }
    },
    /** Photo links expire after ten minutes; fetch fresh ones when an old one fails. */
    async refreshLinks() {
      if (Date.now() - this.refreshedAt < 30_000) return
      this.refreshedAt = Date.now()
      await this.fetchOne(this.id).catch(() => {})
    },
    openApprove() {
      this.checked = []
      this.confirmApprove = true
    },
    openReason(action) {
      this.reasonAction = action
      this.reasonError = ''
      this.reasonOpen = true
    },
    async decide(action, reason) {
      this.busy = action
      this.reasonError = ''
      try {
        await useRiderStore().decide(this.id, action, {
          ...(action === 'approve' ? { checks: this.checked } : {}),
          ...(action.startsWith('renewal/') ? { document: this.app.documents.find((d) => d.type === 'license_renewal')?.id } : {}),
          ...(reason ? { reason } : {}),
        })
        this.refreshedAt = Date.now()
        this.confirmApprove = false
        this.reasonOpen = false
        useSnackbarStore().show(DONE[action])
      } catch (error) {
        const fields = fieldErrors(error)
        if (fields.reason) this.reasonError = fields.reason
        else useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 409) {
          this.confirmApprove = false
          this.reasonOpen = false
          await this.fetchOne(this.id).catch(() => {})
        }
      } finally {
        this.busy = null
      }
    },
    formatDate: date,
    formatDateTime: dateTime,
    formatMobile: mobile,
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
.doc {
  display: block;
  width: 100%;
  padding: 0;
  border: 0;
  background: none;
  cursor: zoom-in;
  text-align: left;
}
.doc:focus-visible {
  outline: 3px solid #000;
  outline-offset: 2px;
  border-radius: 10px;
}
.doc-thumb {
  background: var(--patulod-mist);
  border: 1px solid var(--patulod-line);
}
.doc-label {
  display: block;
  margin-top: 6px;
  font-weight: 600;
}
</style>
