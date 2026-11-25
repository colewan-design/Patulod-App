<template>
  <v-app>
    <router-view />
    <v-snackbar v-model="snackbar.visible" :color="snackbar.color" location="bottom" timeout="4000" rounded="lg">
      {{ snackbar.text }}
    </v-snackbar>
  </v-app>
</template>

<script>
import { mapStores } from 'pinia'
import { useSnackbarStore } from './stores/snackbar'

export default {
  name: 'App',
  computed: {
    ...mapStores(useSnackbarStore),
    snackbar() {
      return this.snackbarStore
    },
  },
}
</script>
