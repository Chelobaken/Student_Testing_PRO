import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

const state = vi.hoisted(() => ({
  auth: null,
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => state.auth,
}))

vi.mock('@/config/features', () => ({
  publicRegistrationEnabled: false,
}))

import {
  ADMIN_ROLES,
  EMPLOYEE_LEARNING_ROLES,
  MENTOR_ROLES,
} from '@/router/roles'
import {
  authGuard,
} from '@/router/guards/auth'
import {
  adminRoutes,
} from '@/router/routes/admin'
import {
  employeeRoutes,
} from '@/router/routes/employee'
import {
  mentorRoutes,
} from '@/router/routes/mentor'

function authState({
  roles = [],
  workspaceRole = null,
} = {}) {
  return {
    initialized: true,
    isAuthenticated: true,
    personId: 17,
    canRefresh: false,
    workspaceRole,
    init: vi.fn(),
    refreshSession: vi.fn(),
    loadCurrentUser: vi.fn(),
    hasAnyRole(...requiredRoles) {
      return requiredRoles.some(
        (role) => roles.includes(role)
      )
    },
  }
}

function routeMeta(routes, name) {
  const route = routes.find(
    (item) => item.name === name
  )

  expect(route).toBeDefined()
  return route.meta
}

function target(meta, fullPath) {
  return {
    fullPath,
    matched: [
      {
        meta,
      },
    ],
  }
}

function forbidden(fullPath) {
  return {
    name: 'forbidden',
    query: {
      from: fullPath,
    },
  }
}

describe('workspace-aware route guard', () => {
  beforeEach(() => {
    state.auth = authState()
  })

  it('blocks mentor routes while a EMPLOYEE + MENTOR account is in employee mode', async () => {
    const meta = routeMeta(
      mentorRoutes,
      'mentor-questions'
    )

    state.auth = authState({
      roles: ['EMPLOYEE', 'MENTOR'],
      workspaceRole: 'EMPLOYEE',
    })

    await expect(
      authGuard(
        target(
          meta,
          '/mentor/questions'
        )
      )
    ).resolves.toEqual(
      forbidden('/mentor/questions')
    )
  })

  it('allows the same mentor route after switching to mentor mode', async () => {
    const meta = routeMeta(
      mentorRoutes,
      'mentor-questions'
    )

    state.auth = authState({
      roles: ['EMPLOYEE', 'MENTOR'],
      workspaceRole: 'MENTOR',
    })

    await expect(
      authGuard(
        target(
          meta,
          '/mentor/questions'
        )
      )
    ).resolves.toBe(true)
  })

  it('keeps mentor screens available in ADMIN mode where the route already allows ADMIN', async () => {
    const meta = routeMeta(
      mentorRoutes,
      'mentor-courses'
    )

    expect(meta.roles).toBe(MENTOR_ROLES)
    expect(meta.workspaceRoles).toBe(
      MENTOR_ROLES
    )

    state.auth = authState({
      roles: ['ADMIN'],
      workspaceRole: 'ADMIN',
    })

    await expect(
      authGuard(
        target(
          meta,
          '/mentor/courses'
        )
      )
    ).resolves.toBe(true)
  })

  it('blocks admin routes while an ADMIN + EMPLOYEE account is in employee mode', async () => {
    const meta = routeMeta(
      adminRoutes,
      'admin-users'
    )

    expect(meta.workspaceRoles).toBe(
      ADMIN_ROLES
    )

    state.auth = authState({
      roles: ['ADMIN', 'EMPLOYEE'],
      workspaceRole: 'EMPLOYEE',
    })

    await expect(
      authGuard(
        target(
          meta,
          '/admin/users'
        )
      )
    ).resolves.toEqual(
      forbidden('/admin/users')
    )
  })

  it('blocks employee-only learning routes while a EMPLOYEE + MENTOR account is in mentor mode', async () => {
    const meta = routeMeta(
      employeeRoutes,
      'article-details'
    )

    expect(meta.workspaceRoles).toBe(
      EMPLOYEE_LEARNING_ROLES
    )

    state.auth = authState({
      roles: ['EMPLOYEE', 'MENTOR'],
      workspaceRole: 'MENTOR',
    })

    await expect(
      authGuard(
        target(
          meta,
          '/articles/11'
        )
      )
    ).resolves.toEqual(
      forbidden('/articles/11')
    )
  })

  it('does not add a workspace-mode restriction to shared results routes', async () => {
    const meta = routeMeta(
      employeeRoutes,
      'results'
    )

    expect(meta.workspaceRoles).toBeUndefined()

    state.auth = authState({
      roles: ['EMPLOYEE', 'MENTOR'],
      workspaceRole: 'EMPLOYEE',
    })

    await expect(
      authGuard(
        target(
          meta,
          '/results'
        )
      )
    ).resolves.toBe(true)

    state.auth.workspaceRole = 'MENTOR'

    await expect(
      authGuard(
        target(
          meta,
          '/results'
        )
      )
    ).resolves.toBe(true)
  })
})
