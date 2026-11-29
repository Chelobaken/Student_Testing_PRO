import {
  describe,
  expect,
  it,
} from 'vitest'

import {
  LEARNING_ROLES,
  EMPLOYEE_LEARNING_ROLES,
  ASSESSMENT_TAKER_ROLES,
  WORKSPACE_ROLES,
} from '@/router/roles'
import {
  employeeRoutes,
} from '@/router/routes/employee'

function route(name) {
  const value = employeeRoutes.find(
    (item) => item.name === name
  )

  expect(value).toBeDefined()
  return value
}

describe('employee public-learning router contract', () => {
  it('keeps public-learning and assessment-taking roles employee-only', () => {
    expect(EMPLOYEE_LEARNING_ROLES).toEqual([
      'EMPLOYEE',
    ])
    expect(ASSESSMENT_TAKER_ROLES).toEqual([
      'EMPLOYEE',
    ])
  })

  it.each([
    'skill-articles',
    'article-details',
  ])('protects %s with the employee-only learning roles', (name) => {
    const value = route(name)

    expect(value.meta).toMatchObject({
      requiresAuth: true,
      roles: EMPLOYEE_LEARNING_ROLES,
      workspaceRoles: EMPLOYEE_LEARNING_ROLES,
    })
  })

  it('protects the assessment route with employee-only assessment-taking roles', () => {
    const value = route('assessment')

    expect(value.meta).toMatchObject({
      requiresAuth: true,
      roles: ASSESSMENT_TAKER_ROLES,
      workspaceRoles: ASSESSMENT_TAKER_ROLES,
    })
  })

  it.each([
    'skills',
    'skill-details',
    'results',
  ])('keeps %s available to role-aware learning views', (name) => {
    const value = route(name)

    expect(value.meta).toMatchObject({
      requiresAuth: true,
      roles: LEARNING_ROLES,
    })
  })

  it.each([
    'home',
    'profile',
  ])('requires workspace roles for %s', (name) => {
    const value = route(name)

    expect(value.meta).toMatchObject({
      requiresAuth: true,
      roles: WORKSPACE_ROLES,
    })
  })
})
