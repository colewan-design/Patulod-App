import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import AppShell from '../components/AppShell.vue'
import LoginView from '../views/LoginView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/login', name: 'login', component: LoginView, meta: { public: true, title: 'Sign in' } },
    {
      path: '/',
      component: AppShell,
      children: [
        { path: '', name: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: 'Overview' } },
        { path: 'riders', name: 'riders', component: () => import('../views/RiderApplicationsView.vue'), meta: { title: 'Riders' } },
        { path: 'riders/:id', name: 'rider', component: () => import('../views/RiderApplicationView.vue'), props: true, meta: { title: 'Rider application' } },
        { path: 'errands', name: 'errands', component: () => import('../views/ErrandsView.vue'), meta: { title: 'Errands' } },
        { path: 'errands/:id', name: 'errand', component: () => import('../views/ErrandView.vue'), props: true, meta: { title: 'Errand' } },
        { path: 'service-areas', name: 'service-areas', component: () => import('../views/ServiceAreasView.vue'), meta: { title: 'Service areas' } },
        { path: 'audit-log', name: 'audit-log', component: () => import('../views/AuditLogView.vue'), meta: { title: 'Audit log' } },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  await auth.restore()
  if (!to.meta.public && !auth.signedIn) return { name: 'login', query: to.fullPath === '/' ? {} : { next: to.fullPath } }
  if (to.name === 'login' && auth.signedIn) return { name: 'dashboard' }
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · Patulod Admin` : 'Patulod Admin'
})

export default router
