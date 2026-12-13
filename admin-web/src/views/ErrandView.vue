<template>
  <div>
    <v-btn variant="text" :prepend-icon="icons.back" class="mb-2 px-2" :to="{ name: 'errands' }">Errands</v-btn>

    <v-skeleton-loader v-if="!errand" type="article, table" />

    <template v-else>
      <div class="d-flex flex-wrap align-center ga-3 mb-2">
        <h1 class="page-title tabular">{{ errand.code }}</h1>
        <errand-status-chip :status="errand.status" />
        <span class="muted">{{ categoryLabel(errand.category) }}</span>
        <v-spacer />
        <v-btn v-if="isActive" variant="outlined" color="error" size="large" @click="openCancel">Cancel this errand</v-btn>
      </div>
      <p class="text-body-1 mb-6 description">{{ errand.description }}</p>

      <v-alert
        v-if="errand.status === 'cancelled'"
        type="error"
        variant="tonal"
        class="mb-6"
        :title="`Cancelled by ${actorLabel(errand.cancelled_by)}`"
      >
        {{ errand.cancel_reason || 'No reason given.' }}
      </v-alert>

      <v-row>
        <v-col cols="12" md="5">
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">People</div>
            <dl class="facts">
              <dt>Customer</dt>
              <dd>
                <router-link v-if="errand.customer" class="text-black" :to="{ name: 'user', params: { id: String(errand.customer.id) } }">
                  {{ errand.customer.name || errand.customer.email }}
                </router-link><br />
                <span class="muted text-body-2">{{ errand.customer?.email }} · {{ formatMobile(errand.customer?.mobile) }}</span>
              </dd>
              <dt>Rider</dt>
              <dd v-if="errand.rider">
                <router-link class="text-black" :to="{ name: 'user', params: { id: String(errand.rider.id) } }">{{ errand.rider.name }}</router-link><br />
                <span class="muted text-body-2">{{ errand.rider.email }} · {{ formatMobile(errand.rider.mobile) }}</span>
              </dd>
              <dd v-else class="muted">None chosen</dd>
            </dl>
          </v-card>

          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">Where</div>
            <dl class="facts">
              <dt>Pickup</dt>
              <dd>{{ errand.pickup.label }}, {{ errand.pickup.address }}<br /><span class="muted text-body-2">{{ errand.pickup.area }}</span></dd>
              <dt>Drop-off</dt>
              <dd>
                {{ errand.dropoff.label }}, {{ errand.dropoff.address }}<br />
                <span class="muted text-body-2">{{ [errand.dropoff.landmark, errand.dropoff.area].filter(Boolean).join(' · ') }}</span>
              </dd>
            </dl>
          </v-card>

          <v-card class="pa-5 mb-4">
            <div class="text-overline muted">Money (informational only)</div>
            <dl class="facts">
              <dt>Suggested fee</dt><dd class="tabular">{{ formatPeso(errand.suggested_fee) }}</dd>
              <dt>Agreed fee</dt><dd class="tabular">{{ formatPeso(errand.agreed_fee) }}</dd>
              <dt v-if="errand.purchase_budget">Purchase</dt><dd v-if="errand.purchase_budget" class="tabular">up to {{ formatPeso(errand.purchase_budget) }}</dd>
              <dt>Paid with</dt><dd>{{ paymentLabel(errand.payment_method) }}, directly to the rider</dd>
            </dl>
          </v-card>

          <v-card v-if="errand.reviews.length" class="pa-5">
            <div class="text-overline muted">Ratings</div>
            <dl class="facts">
              <template v-for="review in errand.reviews" :key="review.by">
                <dt>{{ review.by === 'customer' ? 'Customer rated rider' : 'Rider rated customer' }}</dt>
                <dd>{{ '★'.repeat(review.rating) }}<span v-if="review.comment" class="muted"> “{{ review.comment }}”</span></dd>
              </template>
            </dl>
          </v-card>
        </v-col>

        <v-col cols="12" md="7">
          <v-card class="pa-5 mb-4">
            <div class="text-overline muted mb-2">Timeline</div>
            <v-timeline density="compact" side="end" truncate-line="both">
              <v-timeline-item dot-color="lime" size="x-small">
                <div class="font-weight-medium">Posted</div>
                <div class="muted text-body-2">{{ formatDateTime(errand.posted_at) }}</div>
              </v-timeline-item>
              <v-timeline-item
                v-for="(event, index) in errand.events.filter((e) => e.from)"
                :key="index"
                :dot-color="event.to === 'cancelled' ? 'error' : 'black'"
                size="x-small"
              >
                <div class="font-weight-medium">{{ statusLabel(event.to) }}</div>
                <div class="muted text-body-2">
                  {{ formatDateTime(event.at) }} · {{ actorLabel(event.by) }}<span v-if="event.actor && event.by === 'admin'"> ({{ event.actor.name }})</span>
                </div>
                <div v-if="event.reason" class="text-body-2">“{{ event.reason }}”</div>
              </v-timeline-item>
            </v-timeline>
          </v-card>

          <v-card v-if="errand.photos.length" class="pa-5 mb-4">
            <div class="d-flex align-center mb-3">
              <div class="text-overline muted">Photos</div>
              <v-spacer />
              <span class="text-caption muted">Each view is recorded in the audit log.</span>
            </div>
            <v-row dense>
              <v-col v-for="photo in errand.photos" :key="photo.id" cols="4">
                <button class="doc" type="button" :aria-label="`Open ${photo.label}`" @click="viewing = photo">
                  <v-img :src="photo.url" :alt="photo.label" aspect-ratio="1" class="rounded-lg doc-thumb" @error="refreshLinks" />
                  <span class="doc-label">{{ photo.label }}</span>
                </button>
              </v-col>
            </v-row>
          </v-card>

          <v-card class="pa-5">
            <div class="text-overline muted mb-2">Offers ({{ errand.offers.length }})</div>
            <p v-if="!errand.offers.length" class="muted">No rider offered.</p>
            <v-table v-else density="compact">
              <thead>
                <tr><th>Rider</th><th>Fee</th><th>Time</th><th>Status</th><th>Note</th></tr>
              </thead>
              <tbody>
                <tr v-for="offer in errand.offers" :key="offer.id">
                  <td>{{ offer.rider?.name }}</td>
                  <td class="tabular">{{ formatPeso(offer.fee) }}</td>
                  <td class="tabular">{{ offer.minutes }} min</td>
                  <td class="text-capitalize">{{ offer.status }}</td>
                  <td class="muted">{{ offer.note || '—' }}</td>
                </tr>
              </tbody>
            </v-table>
            <p class="muted text-body-2 mt-4 mb-0">
              {{ errand.message_count }} {{ errand.message_count === 1 ? 'message' : 'messages' }} between the customer and rider.
              Conversations stay private unless one of them reports it.
            </p>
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

    <reason-dialog
      v-model="cancelOpen"
      title="Cancel this errand"
      confirm-label="Cancel errand"
      hint="The customer and the rider both see this reason, and it goes in the audit log. Waiting offers close."
      :busy="cancelling"
      :error="cancelError"
      @submit="cancel"
    />
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { mdiArrowLeft, mdiClose } from '@mdi/js'
import ErrandStatusChip from '../components/ErrandStatusChip.vue'
import ReasonDialog from '../components/ReasonDialog.vue'
import { useErrandStore } from '../stores/errands'
import { useSnackbarStore } from '../stores/snackbar'
import { fieldErrors, messageOf } from '../api/http'
import { dateTime, errandActor, errandCategory, errandStatus, mobile, paymentMethod, peso } from '../utils/format'

const ACTIVE = ['open', 'assigned', 'on_the_way', 'picked_up_or_purchased', 'delivering_or_in_progress']

export default {
  name: 'ErrandView',
  components: { ErrandStatusChip, ReasonDialog },
  props: {
    id: { type: String, required: true },
  },
  data() {
    return {
      viewing: null,
      cancelOpen: false,
      cancelling: false,
      cancelError: '',
      refreshedAt: 0,
      icons: { back: mdiArrowLeft, close: mdiClose },
    }
  },
  computed: {
    ...mapState(useErrandStore, { errand: 'current' }),
    isActive() {
      return ACTIVE.includes(this.errand.status)
    },
  },
  watch: {
    id: { immediate: true, handler: 'load' },
  },
  methods: {
    ...mapActions(useErrandStore, ['fetchOne']),
    async load() {
      useErrandStore().current = null
      try {
        await this.fetchOne(this.id)
        this.refreshedAt = Date.now()
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 404) this.$router.replace({ name: 'errands' })
      }
    },
    /** Photo links expire after ten minutes; fetch fresh ones when an old one fails. */
    async refreshLinks() {
      if (Date.now() - this.refreshedAt < 30_000) return
      this.refreshedAt = Date.now()
      await this.fetchOne(this.id).catch(() => {})
    },
    openCancel() {
      this.cancelError = ''
      this.cancelOpen = true
    },
    async cancel(reason) {
      this.cancelling = true
      this.cancelError = ''
      try {
        await useErrandStore().cancel(this.id, reason)
        this.refreshedAt = Date.now()
        this.cancelOpen = false
        useSnackbarStore().show('Cancelled. The customer and rider have been told why.')
      } catch (error) {
        const fields = fieldErrors(error)
        if (fields.reason) this.cancelError = fields.reason
        else useSnackbarStore().error(messageOf(error))
        if (error.response?.status === 409) {
          this.cancelOpen = false
          await this.fetchOne(this.id).catch(() => {})
        }
      } finally {
        this.cancelling = false
      }
    },
    statusLabel(status) {
      return errandStatus[status]?.label ?? status
    },
    categoryLabel(category) {
      return errandCategory[category] ?? category
    },
    paymentLabel(method) {
      return paymentMethod[method] ?? method
    },
    actorLabel(actor) {
      return errandActor[actor] ?? actor ?? '—'
    },
    formatDateTime: dateTime,
    formatMobile: mobile,
    formatPeso: peso,
  },
}
</script>

<style scoped>
.description {
  white-space: pre-line;
  max-width: 760px;
}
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
