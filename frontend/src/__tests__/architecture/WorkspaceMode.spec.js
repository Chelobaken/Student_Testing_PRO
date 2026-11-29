import {
  beforeEach,
  describe,
  expect,
  it,
} from 'vitest'
import {
  createPinia,
  setActivePinia,
} from 'pinia'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  getSharedLearningContextCache,
} from '@/utils/learningContextCache'

describe('workspace mode', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('discards shared learning context on mode switch, identity change and logout', async () => {
    const auth = useAuthStore()
    auth.setUser({ id: 1, personId: 17, roles: ['EMPLOYEE', 'MENTOR'] })

    const first = getSharedLearningContextCache(auth)
    await first.load('employee:17', () => ({ owner: 1 }))

    auth.setWorkspaceRole('EMPLOYEE')
    const employee = getSharedLearningContextCache(auth)
    expect(employee).not.toBe(first)
    expect(first.isActive()).toBe(false)

    auth.setUser({ id: 1, personId: 18, roles: ['EMPLOYEE', 'MENTOR'] })
    const otherPerson = getSharedLearningContextCache(auth)
    expect(otherPerson).not.toBe(employee)

    auth.clearSession()
    expect(otherPerson.isActive()).toBe(false)
    expect(getSharedLearningContextCache(auth)).toBeNull()
  })

  it('uses one consistent mode for a multi-role account', () => {
    const auth = useAuthStore()

    auth.setUser({
      personId: 17,
      roles: ['EMPLOYEE', 'MENTOR'],
    })

    expect(auth.workspaceRoles).toEqual([
      'MENTOR',
      'EMPLOYEE',
    ])
    expect(auth.workspaceRole).toBe('MENTOR')
    expect(auth.isMentorMode).toBe(true)
    expect(auth.isEmployeeMode).toBe(false)

    auth.setWorkspaceRole('EMPLOYEE')

    expect(auth.workspaceRole).toBe('EMPLOYEE')
    expect(auth.isEmployeeMode).toBe(true)
    expect(auth.isMentorMode).toBe(false)
  })

  it('keeps a valid selected mode after /me refresh', () => {
    const auth = useAuthStore()

    auth.setUser({
      personId: 17,
      roles: ['EMPLOYEE', 'MENTOR'],
    })
    auth.setWorkspaceRole('EMPLOYEE')

    auth.setUser({
      personId: 17,
      roles: ['EMPLOYEE', 'MENTOR'],
    })

    expect(auth.workspaceRole).toBe('EMPLOYEE')
  })

  it('falls back when the selected role is removed', () => {
    const auth = useAuthStore()

    auth.setUser({
      personId: 17,
      roles: ['EMPLOYEE', 'MENTOR'],
    })
    auth.setWorkspaceRole('EMPLOYEE')

    auth.setUser({
      personId: 17,
      roles: ['MENTOR'],
    })

    expect(auth.workspaceRole).toBe('MENTOR')
    expect(auth.activeWorkspaceRole).toBe('MENTOR')
  })

  it('rejects switching to a role the account does not have', () => {
    const auth = useAuthStore()

    auth.setUser({
      personId: 17,
      roles: ['EMPLOYEE'],
    })

    expect(() => {
      auth.setWorkspaceRole('ADMIN')
    }).toThrow(/недоступна/)
  })
})
