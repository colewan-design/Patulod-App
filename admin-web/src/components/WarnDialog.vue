<template>
  <reason-dialog
    :model-value="modelValue"
    title="Warn this person"
    label="What they did wrong"
    color="primary"
    confirm-label="Send warning"
    hint="They see this in their app, with how to appeal. Don't say who reported them."
    :max="500"
    :busy="busy"
    :error="error"
    @update:model-value="$emit('update:modelValue', $event)"
    @submit="warn"
  />
</template>

<script>
import ReasonDialog from './ReasonDialog.vue'
import { useUserStore } from '../stores/users'
import { useSnackbarStore } from '../stores/snackbar'
import { fieldErrors, messageOf } from '../api/http'

/** Sends a warning, from the person's own page or from a report about them. */
export default {
  name: 'WarnDialog',
  components: { ReasonDialog },
  props: {
    modelValue: { type: Boolean, default: false },
    userId: { type: Number, required: true },
  },
  emits: ['update:modelValue', 'warned'],
  data() {
    return { busy: false, error: '' }
  },
  methods: {
    async warn(reason) {
      this.busy = true
      this.error = ''
      try {
        await useUserStore().warn(this.userId, reason)
        this.$emit('update:modelValue', false)
        this.$emit('warned')
        useSnackbarStore().show('Warned. They see it in their app.')
      } catch (error) {
        this.error = fieldErrors(error).reason ?? messageOf(error)
      } finally {
        this.busy = false
      }
    },
  },
}
</script>
