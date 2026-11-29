import {
  createRouter,
  createWebHistory,
} from 'vue-router'

import {
  publicRoutes,
} from './routes/public'

import {
  employeeRoutes,
} from './routes/employee'

import {
  mentorRoutes,
} from './routes/mentor'

import {
  adminRoutes,
} from './routes/admin'

import {
  devRoutes,
} from './routes/dev'

import {
  authGuard,
} from './guards/auth'

const router = createRouter({
  history:
    createWebHistory(
      import.meta.env.BASE_URL
    ),

  routes: [
    ...publicRoutes,
    ...employeeRoutes,
    ...mentorRoutes,
    ...adminRoutes,
    ...(import.meta.env.DEV
      ? devRoutes
      : []),

    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',

      component: () =>
        import(
          '@/views/NotFoundView.vue'
        ),
    },
  ],

  scrollBehavior(
    to,
    from,
    savedPosition
  ) {
    if (savedPosition) {
      return savedPosition
    }

    return {
      top: 0,
    }
  },
})

router.beforeEach(authGuard)

export default router
