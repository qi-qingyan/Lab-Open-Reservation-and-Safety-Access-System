import { createRouter, createWebHashHistory } from 'vue-router'
import { store } from './store'

const routes = [
  { path: '/login', component: () => import('./views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('./views/Layout.vue'),
    redirect: '/home',
    children: [
      { path: 'home', component: () => import('./views/Home.vue'), meta: { title: '实验室' } },
      { path: 'reserve/:labId?', component: () => import('./views/Reserve.vue'), meta: { title: '预约' } },
      { path: 'mine', component: () => import('./views/Mine.vue'), meta: { title: '我的预约' } },
      { path: 'exam', component: () => import('./views/Exam.vue'), meta: { title: '安全考试' } },
      { path: 'permits', component: () => import('./views/Permits.vue'), meta: { title: '准入凭证' } },
      { path: 'profile', component: () => import('./views/Profile.vue'), meta: { title: '我的' } }
    ]
  }
]

const router = createRouter({ history: createWebHashHistory(), routes })

router.beforeEach((to) => {
  if (to.meta.public) return true
  if (!store.user) return '/login'
  return true
})

export default router