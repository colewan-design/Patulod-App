import { defineStore } from 'pinia'

/** One message at a time along the bottom of the screen. */
export const useSnackbarStore = defineStore('snackbar', {
  state: () => ({
    visible: false,
    text: '',
    color: 'primary',
  }),

  actions: {
    show(text, color = 'primary') {
      this.text = text
      this.color = color
      this.visible = true
    },
    error(text) {
      this.show(text, 'error')
    },
  },
})
