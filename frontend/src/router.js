import { createRouter, createWebHashHistory } from 'vue-router'
import { store } from './store'

const routes = [
  { path: '/login', component: () => import('./views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('./views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', component: () => import('./views/Dashboard.vue'), meta: { title: '统计概览', staff: true } },
      { path: 'labs', component: () => import('./views/Labs.vue'), meta: { title: '实验室' } },
      { path: 'reservations', component: () => import('./views/Reservations.vue'), meta: { title: '我的预约' } },
      { path: 'review', component: () => import('./views/Review.vue'), meta: { title: '预约审批', staff: true } },
      { path: 'exam', component: () => import('./views/Exam.vue'), meta: { title: '安全考试' } },
      { path: 'permits', component: () => import('./views/Permits.vue'), meta: { title: '准入凭证' } },
      { path: 'gate', component: () => import('./views/Gate.vue'), meta: { title: '门禁核验' } },
      { path: 'usage', component: () => import('./views/Usage.vue'), meta: { title: '使用登记' } },
      { path: 'faults', component: () => import('./views/Faults.vue'), meta: { title: '故障报修' } },
      { path: 'admin', component: () => import('./views/Admin.vue'), meta: { title: '用户管理', staff: true } },
      { path: 'audit', component: () => import('./views/Audit.vue'), meta: { title: '审计日志', admin: true } }
    ]
  }
]

const router = createRouter({ history: createWebHashHistory(), routes })

router.beforeEach((to) => {
  if (to.meta.public) return true
  if (!store.user) return '/login'
  if (to.meta.staff && !store.isStaff) return '/labs'
  if (to.meta.admin && !store.isAdmin) return '/labs'
  return true
})

export default router