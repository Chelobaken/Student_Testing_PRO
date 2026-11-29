import {
  describe,
  expect,
  it,
} from 'vitest'

import {
  adminRoutes,
} from '@/router/routes/admin'
import {
  employeeRoutes,
} from '@/router/routes/employee'
import {
  mentorRoutes,
} from '@/router/routes/mentor'

import {
  NAV_KEYS,
} from '@/navigation/navigation.config'
import {
  getActiveNavigationKey,
  getWorkspaceNavigation,
  resolveBreadcrumbs,
} from '@/navigation/navigation'

function routeNames() {
  return new Set(
    [
      ...employeeRoutes,
      ...mentorRoutes,
      ...adminRoutes,
    ].map((route) => route.name)
  )
}

describe('workspace navigation config', () => {
  it('builds employee navigation from the shared config', () => {
    const sections =
      getWorkspaceNavigation('EMPLOYEE')

    expect(
      sections.map((section) => section.key)
    ).toEqual([
      'learning',
      'account',
    ])

    expect(
      sections.flatMap(
        (section) =>
          section.items.map(
            (item) => item.key
          )
      )
    ).toEqual([
      NAV_KEYS.HOME,
      NAV_KEYS.SKILLS,
      NAV_KEYS.RESULTS,
      NAV_KEYS.PROFILE,
    ])
  })

  it('supports workspace-specific labels without duplicating destinations', () => {
    const mentorSkills =
      getWorkspaceNavigation('MENTOR')
        .flatMap(
          (section) => section.items
        )
        .find(
          (item) =>
            item.key ===
            NAV_KEYS.SKILLS
        )

    const adminSkills =
      getWorkspaceNavigation('ADMIN')
        .flatMap(
          (section) => section.items
        )
        .find(
          (item) =>
            item.key ===
            NAV_KEYS.SKILLS
        )

    expect(
      mentorSkills?.label
    ).toBe('Мои навыки')

    expect(
      adminSkills?.label
    ).toBe('Доступные навыки')
  })


  it('keeps sidebar destinations stable and command-free', () => {
    for (const role of [
      'EMPLOYEE',
      'MENTOR',
      'ADMIN',
    ]) {
      const sections =
        getWorkspaceNavigation(role)

      const keys = sections.flatMap(
        (section) =>
          section.items.map(
            (item) => item.key
          )
      )

      expect(keys).not.toContain(
        NAV_KEYS.MENTOR_ASSESSMENT_CREATE
      )

      expect(new Set(keys).size).toBe(
        keys.length
      )

      expect(keys).toContain(
        NAV_KEYS.HOME
      )

      expect(keys).toContain(
        NAV_KEYS.PROFILE
      )
    }
  })

  it('uses the same section vocabulary for mentor and admin responsibilities', () => {
    const mentorSections =
      getWorkspaceNavigation('MENTOR')

    const adminSections =
      getWorkspaceNavigation('ADMIN')

    expect(
      mentorSections.map(
        (section) => section.label
      )
    ).toEqual([
      'Обучение',
      'Учебный контент',
      'Нагрузка',
      'Аккаунт',
    ])

    expect(
      adminSections.map(
        (section) => section.label
      )
    ).toEqual([
      'Обзор',
      'Корпоративная структура',
      'Назначения и нагрузка',
      'Учебный контент',
      'Управление доступом',
      'Система',
      'Аккаунт',
    ])

    const systemSection =
      adminSections.find(
        (section) =>
          section.label === 'Система'
      )

    expect(
      systemSection?.items.map(
        (item) => item.key
      )
    ).toEqual([
      NAV_KEYS.ADMIN_DATABASE_BACKUPS,
      NAV_KEYS.ADMIN_AI_USAGE,
      NAV_KEYS.ADMIN_AI_SETTINGS,
    ])
  })

  it('references only existing workspace routes', () => {
    const names = routeNames()

    for (const role of [
      'EMPLOYEE',
      'MENTOR',
      'ADMIN',
    ]) {
      const items =
        getWorkspaceNavigation(role)
          .flatMap(
            (section) =>
              section.items
          )

      for (const item of items) {
        expect(
          names.has(item.route.name)
        ).toBe(true)
      }
    }
  })
})

describe('route navigation metadata', () => {
  it('uses navKey as the single sidebar participation marker', () => {
    const routes = [
      ...employeeRoutes,
      ...mentorRoutes,
      ...adminRoutes,
    ]

    for (const route of routes) {
      expect(route.meta.sidebar).toBeUndefined()
      expect(route.meta.navKey).toBeTruthy()
    }
  })

  it('keeps the whole employee learning flow under the skills nav key', () => {
    const learningRouteNames = [
      'skills',
      'skill-details',
      'skill-articles',
      'article-details',
      'assessment',
    ]

    for (
      const routeName of
      learningRouteNames
    ) {
      const route =
        employeeRoutes.find(
          (candidate) =>
            candidate.name ===
            routeName
        )

      expect(route?.meta.navKey).toBe(
        NAV_KEYS.SKILLS
      )

      expect(
        route?.meta.breadcrumbKey
      ).toBe(routeName)
    }
  })

  it('treats assessment creation as a contextual action under questions', () => {
    const route = mentorRoutes.find(
      (candidate) =>
        candidate.name ===
        'mentor-assessment-create'
    )

    expect(route?.meta.navKey).toBe(
      NAV_KEYS.MENTOR_QUESTIONS
    )

    expect(route?.meta.breadcrumbKey).toBe(
      'mentor-assessment-create'
    )
  })

  it('gives the database backups route its own navigation identity', () => {
    const route = adminRoutes.find(
      (candidate) =>
        candidate.name ===
        'admin-database-backups'
    )

    expect(route?.meta.navKey).toBe(
      NAV_KEYS.ADMIN_DATABASE_BACKUPS
    )
    expect(route?.meta.breadcrumbKey).toBe(
      'admin-database-backups'
    )
  })

  it('exposes active nav key through a single helper', () => {
    expect(
      getActiveNavigationKey({
        meta: {
          navKey: NAV_KEYS.RESULTS,
        },
      })
    ).toBe(NAV_KEYS.RESULTS)
  })
})

describe('breadcrumb config', () => {
  it('builds a skill breadcrumb with a safe id fallback', () => {
    const crumbs = resolveBreadcrumbs({
      name: 'skill-details',
      params: {
        skillId: '42',
      },
      query: {
        departmentId: '3',
      },
      meta: {
        breadcrumbKey:
          'skill-details',
      },
    })

    expect(
      crumbs.map((crumb) => crumb.label)
    ).toEqual([
      'Навыки',
      'Навык',
    ])

    expect(crumbs[0].to).toEqual({
      name: 'skills',
      query: {
        departmentId: '3',
      },
    })

    expect(crumbs[1].current).toBe(true)
    expect(crumbs[1].to).toBeNull()
  })

  it('accepts loaded entity names for a deep article breadcrumb', () => {
    const crumbs = resolveBreadcrumbs(
      {
        name: 'article-details',
        params: {
          articleId: '9',
        },
        query: {
          skillId: '42',
          departmentId: '3',
        },
        meta: {
          breadcrumbKey:
            'article-details',
        },
      },
      {
        skillName: 'Java',
        articleTitle: 'ООП',
      }
    )

    expect(
      crumbs.map((crumb) => crumb.label)
    ).toEqual([
      'Навыки',
      'Java',
      'Статьи',
      'ООП',
    ])

    expect(crumbs[1].to).toEqual({
      name: 'skill-details',
      params: {
        skillId: '42',
      },
      query: {
        departmentId: '3',
      },
    })

    expect(crumbs[2].to).toEqual({
      name: 'skill-articles',
      params: {
        skillId: '42',
      },
      query: {
        departmentId: '3',
      },
    })
  })

  it('keeps assessment breadcrumbs useful even without article context', () => {
    const crumbs = resolveBreadcrumbs({
      name: 'assessment',
      params: {
        assessmentId: '17',
      },
      query: {
        assignmentId: '5',
      },
      meta: {
        breadcrumbKey: 'assessment',
      },
    })

    expect(
      crumbs.map((crumb) => crumb.label)
    ).toEqual([
      'Навыки',
      'Ассессмент',
    ])
  })

  it('supports a richer assessment breadcrumb when page context is available', () => {
    const crumbs = resolveBreadcrumbs(
      {
        name: 'assessment',
        params: {
          assessmentId: '17',
        },
        query: {},
        meta: {
          breadcrumbKey: 'assessment',
        },
      },
      {
        skillId: '42',
        skillName: 'Java',
        articleId: '9',
        articleTitle: 'ООП',
        assessmentTitle: 'Наследование',
      }
    )

    expect(
      crumbs.map((crumb) => crumb.label)
    ).toEqual([
      'Навыки',
      'Java',
      'Статьи',
      'ООП',
      'Наследование',
    ])
  })

  it('can compose static mentor breadcrumbs from the same destination catalog', () => {
    const crumbs = resolveBreadcrumbs({
      name: 'mentor-assessment-create',
      params: {},
      query: {},
      meta: {
        breadcrumbKey:
          'mentor-assessment-create',
      },
    })

    expect(
      crumbs.map((crumb) => crumb.label)
    ).toEqual([
      'Вопросы',
      'Создать ассессмент',
    ])

    expect(crumbs[0].to).toEqual({
      name: 'mentor-questions',
    })
  })
})
