<template>
  <v-main class="login">
    <div class="login-grid">
      <section class="login-brand">
        <span class="patulod-mark login-mark" aria-hidden="true" />
        <h1 class="mt-6">
          <span class="logo-tag">Komyuter</span>
          <span class="text-white ml-2">Admin</span>
        </h1>
        <p class="mt-4 text-grey-lighten-1">Rider verification, service areas and the audit trail for Baguio City and La Trinidad.</p>
      </section>

      <section class="login-form">
        <v-card class="pa-8" width="100%" max-width="420">
          <template v-if="step === 'password'">
            <h2 class="page-title mb-1">Sign in</h2>
            <p class="muted mb-6">Your password, then a code we email you.</p>
            <v-form @submit.prevent="sendCode">
              <v-text-field
                v-model="email"
                label="Email"
                type="email"
                autocomplete="username"
                :error-messages="errors.email"
                autofocus
              />
              <v-text-field
                v-model="password"
                label="Password"
                :type="showPassword ? 'text' : 'password'"
                autocomplete="current-password"
                :append-inner-icon="showPassword ? icons.hide : icons.show"
                :error-messages="errors.password"
                @click:append-inner="showPassword = !showPassword"
              />
              <v-alert v-if="message" type="error" variant="tonal" density="compact" class="mb-4">{{ message }}</v-alert>
              <v-btn type="submit" color="primary" size="large" block :loading="busy" :disabled="!email || !password">Continue</v-btn>
            </v-form>
          </template>

          <template v-else>
            <h2 class="page-title mb-1">Check your email</h2>
            <p class="muted mb-6">We sent a 6-digit code to <strong class="text-black">{{ email }}</strong>. It works for 10 minutes.</p>
            <v-form @submit.prevent="verifyCode">
              <v-otp-input v-model="code" length="6" type="number" variant="outlined" :error="!!errors.code" autofocus @finish="verifyCode" />
              <p v-if="errors.code" class="text-error text-body-2 mb-2">{{ errors.code }}</p>
              <v-alert v-if="message" type="error" variant="tonal" density="compact" class="mb-4">{{ message }}</v-alert>
              <v-btn type="submit" color="primary" size="large" block class="mt-2" :loading="busy" :disabled="code.length !== 6">Sign in</v-btn>
              <v-btn variant="text" block class="mt-2" @click="startOver">Use a different account</v-btn>
            </v-form>
          </template>
        </v-card>
      </section>
    </div>
  </v-main>
</template>

<script>
import { mapActions } from 'pinia'
import { mdiEyeOffOutline, mdiEyeOutline } from '@mdi/js'
import { useAuthStore } from '../stores/auth'
import { fieldErrors, messageOf } from '../api/http'

export default {
  name: 'LoginView',
  data() {
    return {
      step: 'password',
      email: '',
      password: '',
      code: '',
      showPassword: false,
      busy: false,
      errors: {},
      message: '',
      icons: { show: mdiEyeOutline, hide: mdiEyeOffOutline },
    }
  },
  methods: {
    ...mapActions(useAuthStore, ['requestCode', 'verify']),

    async sendCode() {
      await this.run(async () => {
        await this.requestCode(this.email, this.password)
        this.password = ''
        this.step = 'code'
      })
    },

    async verifyCode() {
      if (this.busy || this.code.length !== 6) return
      await this.run(async () => {
        await this.verify(this.code)
        this.$router.replace(this.$route.query.next || { name: 'dashboard' })
      })
      if (this.errors.code) this.code = ''
    },

    startOver() {
      this.step = 'password'
      this.code = ''
      this.errors = {}
      this.message = ''
    },

    async run(work) {
      this.busy = true
      this.errors = {}
      this.message = ''
      try {
        await work()
      } catch (error) {
        this.errors = fieldErrors(error)
        if (Object.keys(this.errors).length === 0) this.message = messageOf(error)
      } finally {
        this.busy = false
      }
    },
  },
}
</script>

<style scoped>
.login {
  min-height: 100vh;
  background: #000;
}
.login-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  min-height: 100vh;
}
.login-brand {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 64px;
  max-width: 560px;
  margin-left: auto;
}
.login-brand h1 {
  font-size: 2.6rem;
  font-weight: 700;
  letter-spacing: -0.03em;
}
.login-mark {
  height: 120px;
  color: var(--patulod-lime);
}
.login-form {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
  background: var(--patulod-mist);
  border-radius: 28px 0 0 28px;
}
@media (max-width: 900px) {
  .login-grid {
    grid-template-columns: 1fr;
  }
  .login-brand {
    padding: 40px 24px 24px;
    margin: 0;
  }
  .login-mark {
    height: 72px;
  }
  .login-form {
    border-radius: 28px 28px 0 0;
    padding: 24px 16px;
    align-items: flex-start;
  }
}
</style>
