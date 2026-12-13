<template>
  <v-app-bar color="black" flat height="68">
    <v-app-bar-nav-icon v-if="mobile" color="white" aria-label="Menu" @click="drawer = !drawer" />
    <router-link :to="{ name: 'dashboard' }" class="brand d-flex align-center ml-4">
      <span class="patulod-mark brand-mark" aria-hidden="true" />
      <span class="logo-tag text-h6 ml-2">Komyuter</span>
      <span class="text-subtitle-1 ml-2 text-white">Admin</span>
    </router-link>
    <v-spacer />
    <span v-if="user && !mobile" class="text-body-2 text-grey-lighten-1 mr-3">{{ user.name || user.email }}</span>
    <v-btn variant="outlined" color="white" class="mr-4" :loading="signingOut" @click="signOut">Sign out</v-btn>
  </v-app-bar>

  <v-navigation-drawer v-model="drawer" :permanent="!mobile" :temporary="mobile" width="248" border="0" color="white">
    <v-list nav density="comfortable" class="pt-4 px-3" color="black">
      <v-list-item
        v-for="item in nav"
        :key="item.name"
        :to="{ name: item.name }"
        :exact="item.name === 'dashboard'"
        :prepend-icon="item.icon"
        rounded="lg"
        class="mb-1"
      >
        <v-list-item-title class="font-weight-medium">{{ item.label }}</v-list-item-title>
        <template v-if="item.name === 'riders' && pendingCount" #append>
          <v-chip color="lime" class="font-weight-bold">{{ pendingCount }}</v-chip>
        </template>
        <template v-else-if="item.name === 'reports' && openCount" #append>
          <v-chip color="lime" class="font-weight-bold">{{ openCount }}</v-chip>
        </template>
      </v-list-item>
    </v-list>
  </v-navigation-drawer>

  <v-main>
    <v-container class="py-8 px-6" style="max-width: 1200px">
      <router-view />
    </v-container>
  </v-main>
</template>

<script>
import { mapActions, mapState } from 'pinia'
import {
  mdiAccountCheckOutline,
  mdiAccountMultipleOutline,
  mdiClipboardTextOutline,
  mdiFlagOutline,
  mdiHistory,
  mdiMapOutline,
  mdiViewDashboardOutline,
} from '@mdi/js'
import { useAuthStore } from '../stores/auth'
import { useReportStore } from '../stores/reports'
import { useRiderStore } from '../stores/riders'

export default {
  name: 'AppShell',
  data() {
    return {
      drawer: true,
      signingOut: false,
      nav: [
        { name: 'dashboard', label: 'Overview', icon: mdiViewDashboardOutline },
        { name: 'riders', label: 'Riders', icon: mdiAccountCheckOutline },
        { name: 'errands', label: 'Errands', icon: mdiClipboardTextOutline },
        { name: 'reports', label: 'Reports', icon: mdiFlagOutline },
        { name: 'users', label: 'Accounts', icon: mdiAccountMultipleOutline },
        { name: 'service-areas', label: 'Service areas', icon: mdiMapOutline },
        { name: 'audit-log', label: 'Audit log', icon: mdiHistory },
      ],
    }
  },
  computed: {
    ...mapState(useAuthStore, ['user']),
    ...mapState(useRiderStore, ['pendingCount']),
    ...mapState(useReportStore, ['openCount']),
    mobile() {
      return this.$vuetify.display.mdAndDown
    },
  },
  watch: {
    mobile: {
      immediate: true,
      handler(isMobile) {
        this.drawer = !isMobile
      },
    },
  },
  created() {
    if (this.pendingCount === null) this.fetchList({ status: 'pending' }).catch(() => {})
    if (this.openCount === null) useReportStore().fetchOpenCount().catch(() => {})
  },
  methods: {
    ...mapActions(useAuthStore, ['logout']),
    ...mapActions(useRiderStore, ['fetchList']),
    async signOut() {
      this.signingOut = true
      try {
        await this.logout()
      } finally {
        this.signingOut = false
        this.$router.push({ name: 'login' })
      }
    },
  },
}
</script>

<style scoped>
.brand {
  text-decoration: none;
  color: var(--patulod-lime);
}
.brand-mark {
  height: 34px;
  color: var(--patulod-lime);
}
</style>
