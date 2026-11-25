<template>
  <v-chip :color="look.color" :class="`text-${look.text} font-weight-bold`">{{ look.label }}</v-chip>
</template>

<script>
import { riderStatus } from '../utils/format'

/** Pending = lime (needs attention) · Approved = black with lime · Rejected/Suspended = red (design.md §8). */
export default {
  name: 'RiderStatusChip',
  props: {
    status: { type: String, required: true },
  },
  computed: {
    look() {
      return riderStatus[this.status] ?? { label: this.status, color: 'mist', text: 'black' }
    },
  },
}
</script>
