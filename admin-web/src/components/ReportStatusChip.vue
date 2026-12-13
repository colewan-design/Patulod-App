<template>
  <v-chip :color="look.color" :class="`text-${look.text} font-weight-bold`">{{ look.label }}</v-chip>
</template>

<script>
const LOOKS = {
  open: { label: 'Open', color: 'lime', text: 'black' },
  resolved: { label: 'Acted on', color: 'black', text: 'lime' },
  dismissed: { label: 'No action needed', color: 'grey-lighten-2', text: 'black' },
}

/** Open = lime (needs an administrator) · acted on = black with lime · no action needed = grey. */
export default {
  name: 'ReportStatusChip',
  props: {
    status: { type: String, required: true },
  },
  computed: {
    look() {
      return LOOKS[this.status] ?? { label: this.status, color: 'mist', text: 'black' }
    },
  },
}
</script>
