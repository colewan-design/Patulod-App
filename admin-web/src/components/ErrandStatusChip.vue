<template>
  <v-chip :color="look.color" :class="`text-${look.text} font-weight-bold`">{{ look.label }}</v-chip>
</template>

<script>
import { errandStatus } from '../utils/format'

/** Open = lime (waiting on riders) · in progress = black with lime · cancelled = red · done and expired = grey. */
export default {
  name: 'ErrandStatusChip',
  props: {
    status: { type: String, required: true },
  },
  computed: {
    look() {
      return errandStatus[this.status] ?? { label: this.status, color: 'mist', text: 'black' }
    },
  },
}
</script>
