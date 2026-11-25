<template>
  <v-dialog :model-value="modelValue" max-width="520" @update:model-value="$emit('update:modelValue', $event)">
    <v-card class="pa-2">
      <v-card-title class="text-h6 font-weight-bold">{{ title }}</v-card-title>
      <v-card-text>
        <p class="muted mb-4">{{ hint }}</p>
        <v-textarea
          v-model="reason"
          label="Reason"
          rows="3"
          auto-grow
          counter="500"
          :error-messages="error"
          autofocus
        />
      </v-card-text>
      <v-card-actions class="px-4 pb-4">
        <v-spacer />
        <v-btn variant="text" @click="$emit('update:modelValue', false)">Cancel</v-btn>
        <v-btn color="error" variant="flat" :loading="busy" :disabled="reason.trim().length < 5" @click="submit">
          {{ confirmLabel }}
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script>
/** Asks for the reason a rejection or suspension needs. The rider is shown it. */
export default {
  name: 'ReasonDialog',
  props: {
    modelValue: { type: Boolean, default: false },
    title: { type: String, required: true },
    hint: { type: String, default: 'The rider sees this reason in their app, so write it to them.' },
    confirmLabel: { type: String, required: true },
    busy: { type: Boolean, default: false },
    error: { type: String, default: '' },
  },
  emits: ['update:modelValue', 'submit'],
  data() {
    return { reason: '' }
  },
  watch: {
    modelValue(open) {
      if (open) this.reason = ''
    },
  },
  methods: {
    submit() {
      this.$emit('submit', this.reason.trim())
    },
  },
}
</script>
