<template>
  <div>
    <h1 class="page-title">Service areas</h1>
    <p class="muted mb-6">Where errands can start and end. Switching an area off stops new requests there; nothing else changes.</p>

    <v-skeleton-loader v-if="loading && !areas.length" type="card, card" />

    <v-row>
      <v-col v-for="area in areas" :key="area.id" cols="12" md="6">
        <v-card class="pa-5" height="100%">
          <div class="d-flex align-start">
            <div>
              <div class="text-h6 font-weight-bold">{{ area.name }}</div>
              <div class="muted text-body-2">{{ describe(area.boundary) }}</div>
            </div>
            <v-spacer />
            <v-switch
              :model-value="area.enabled"
              color="black"
              inset
              hide-details
              :loading="saving === area.id"
              :label="area.enabled ? 'On' : 'Off'"
              @update:model-value="toggle(area, $event)"
            />
          </div>

          <v-img v-if="previewUrl(area)" :src="previewUrl(area)" :alt="`Map of the ${area.name} boundary`" aspect-ratio="2" cover class="rounded-lg mt-4 bg-grey-lighten-3" />

          <div class="d-flex align-center mt-4">
            <span class="text-caption muted">Changed {{ formatDateTime(area.updated_at) }}</span>
            <v-spacer />
            <v-btn variant="outlined" @click="edit(area)">Edit boundary</v-btn>
          </div>
        </v-card>
      </v-col>
    </v-row>

    <v-card class="pa-5 mt-6">
      <div class="text-h6 font-weight-bold">Asked for outside these areas</div>
      <p class="muted mb-2">How often customers picked a place in a town you don't serve. Only the town is counted.</p>
      <p v-if="!outside.length" class="muted mb-0">None in the last six months.</p>
      <v-table v-else density="compact">
        <thead><tr><th class="pl-0">Month</th><th>Town</th><th class="text-right pr-0">Requests</th></tr></thead>
        <tbody>
          <tr v-for="row in outside" :key="row.month + row.town">
            <td class="tabular pl-0">{{ row.month }}</td>
            <td>{{ row.town }}</td>
            <td class="tabular text-right pr-0">{{ row.requests }}</td>
          </tr>
        </tbody>
      </v-table>
    </v-card>

    <v-dialog v-model="editing" max-width="720">
      <v-card v-if="draftArea" class="pa-2">
        <v-card-title class="text-h6 font-weight-bold">{{ draftArea.name }} boundary</v-card-title>
        <v-card-text>
          <p class="muted mb-4">
            A GeoJSON Polygon or MultiPolygon in [longitude, latitude] order. Draw one at geojson.io and paste the geometry here.
          </p>
          <v-textarea v-model="draft" rows="12" class="code" :error-messages="draftError" spellcheck="false" />
        </v-card-text>
        <v-card-actions class="px-4 pb-4">
          <v-spacer />
          <v-btn variant="text" @click="editing = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="saving === draftArea.id" @click="saveBoundary">Save boundary</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
  </div>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import { useServiceAreaStore } from '../stores/serviceAreas'
import { useSnackbarStore } from '../stores/snackbar'
import { fieldErrors, messageOf } from '../api/http'
import { dateTime } from '../utils/format'

// Optional: a Mapbox public token (URL-restricted to this portal) for boundary previews.
const MAPBOX_TOKEN = import.meta.env.VITE_MAPBOX_TOKEN

/** At most 80 points a ring: the preview's outline travels in its URL, which has a length limit. */
function outline(boundary) {
  const thin = (ring) => {
    const step = Math.ceil(ring.length / 80)
    return ring.filter((_, i) => i % step === 0 || i === ring.length - 1).map((p) => p.map((n) => Number(n.toFixed(4))))
  }
  return {
    type: boundary.type,
    coordinates: boundary.type === 'MultiPolygon' ? boundary.coordinates.map((rings) => rings.map(thin)) : boundary.coordinates.map(thin),
  }
}

export default {
  name: 'ServiceAreasView',
  data() {
    return { saving: null, editing: false, draftArea: null, draft: '', draftError: '' }
  },
  computed: {
    ...mapState(useServiceAreaStore, ['areas', 'outside', 'loading']),
  },
  created() {
    Promise.all([this.fetch(), this.fetchOutside()]).catch((error) => useSnackbarStore().error(messageOf(error)))
  },
  methods: {
    ...mapActions(useServiceAreaStore, ['fetch', 'fetchOutside', 'update']),
    async toggle(area, enabled) {
      this.saving = area.id
      try {
        await this.update(area.id, { enabled })
        useSnackbarStore().show(`${area.name} is ${enabled ? 'on' : 'off'}.`)
      } catch (error) {
        useSnackbarStore().error(messageOf(error))
      } finally {
        this.saving = null
      }
    },
    edit(area) {
      this.draftArea = area
      this.draft = JSON.stringify(area.boundary, null, 2)
      this.draftError = ''
      this.editing = true
    },
    async saveBoundary() {
      let boundary
      try {
        boundary = JSON.parse(this.draft)
      } catch {
        this.draftError = "That isn't valid JSON."
        return
      }
      this.saving = this.draftArea.id
      try {
        await this.update(this.draftArea.id, { boundary })
        this.editing = false
        useSnackbarStore().show(`${this.draftArea.name} boundary saved.`)
      } catch (error) {
        this.draftError = fieldErrors(error).boundary ?? messageOf(error)
      } finally {
        this.saving = null
      }
    },
    describe(boundary) {
      const rings = boundary.type === 'MultiPolygon' ? boundary.coordinates.flat() : boundary.coordinates
      const points = rings.flat()
      const lngs = points.map((p) => p[0])
      const lats = points.map((p) => p[1])
      const span = (values) => `${Math.min(...values).toFixed(3)}–${Math.max(...values).toFixed(3)}`
      return `${boundary.type} · ${span(lats)}° N, ${span(lngs)}° E`
    },
    previewUrl(area) {
      if (!MAPBOX_TOKEN) return null
      const feature = {
        type: 'Feature',
        properties: { stroke: '#000000', 'stroke-width': 3, fill: '#d5e970', 'fill-opacity': 0.35 },
        geometry: outline(area.boundary),
      }
      const overlay = encodeURIComponent(JSON.stringify(feature))
      return `https://api.mapbox.com/styles/v1/mapbox/light-v11/static/geojson(${overlay})/auto/640x320@2x?padding=24&access_token=${MAPBOX_TOKEN}`
    },
    formatDateTime: dateTime,
  },
}
</script>

<style scoped>
.code :deep(textarea) {
  font-family: ui-monospace, 'Cascadia Code', Consolas, monospace !important;
  font-size: 13px;
}
</style>
