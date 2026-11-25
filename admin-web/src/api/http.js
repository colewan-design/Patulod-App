import axios from 'axios'

/**
 * The admin API. It authenticates with the session cookie the sign-in sets
 * (never a token), and sends Laravel's CSRF token back with every write.
 */
const http = axios.create({
  baseURL: '/api/v1/admin',
  withCredentials: true,
  withXSRFToken: true,
  headers: { Accept: 'application/json' },
})

/** Laravel issues the CSRF cookie here; call it before the first write. */
export function ensureCsrf() {
  return axios.get('/sanctum/csrf-cookie', { withCredentials: true })
}

// An expired CSRF token (419) is refreshed and the request tried once more.
// A lost session (401) sends the person back to sign in.
http.interceptors.response.use(undefined, async (error) => {
  const { response, config } = error
  if (response?.status === 419 && !config._retried) {
    config._retried = true
    await ensureCsrf()
    return http(config)
  }
  if (response?.status === 401 && !config.url?.startsWith('/login')) {
    const [{ useAuthStore }, { default: router }] = await Promise.all([import('../stores/auth'), import('../router')])
    useAuthStore().user = null
    if (router.currentRoute.value.name !== 'login') {
      router.push({ name: 'login', query: { next: router.currentRoute.value.fullPath } })
    }
  }
  return Promise.reject(error)
})

/** The message to show for a failed request. */
export function messageOf(error) {
  if (error.response?.status === 429) return 'Too many attempts. Wait a minute and try again.'
  return error.response?.data?.message ?? "Couldn't reach the server. Check your connection and try again."
}

/** Laravel's field errors from a 422, as { field: 'first message' }. */
export function fieldErrors(error) {
  const errors = error.response?.status === 422 ? error.response.data.errors ?? {} : {}
  return Object.fromEntries(Object.entries(errors).map(([field, messages]) => [field, messages[0]]))
}

export default http
