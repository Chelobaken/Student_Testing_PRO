import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

vi.mock('@/api', () => ({
  membershipsApi: {
    getTeamMemberships: vi.fn(),
    addPersonToTeam: vi.fn(),
    updateTeamMembershipStatus: vi.fn(),
  },
  usersApi: {
    getPeople: vi.fn(),
  },
  getApiErrorMessage: vi.fn(
    (error, fallback) => error?.message || fallback
  ),
}))

import {
  membershipsApi,
  usersApi,
} from '@/api'

import {
  useAdminTeamMembers,
} from '@/composables/admin/teams/useAdminTeamMembers'

function deferred() {
  let resolve
  let reject

  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })

  return {
    promise,
    resolve,
    reject,
  }
}

function peopleFixture() {
  return [
    {
      id: 10,
      firstName: 'Анна',
      lastName: 'Иванова',
      email: 'anna@example.com',
      phone: '+70000000001',
    },
    {
      id: 20,
      firstName: 'Борис',
      lastName: 'Петров',
      email: 'boris@example.com',
      phone: '+70000000002',
    },
    {
      id: 30,
      firstName: 'Вера',
      lastName: 'Сидорова',
      email: 'vera@example.com',
      phone: '+70000000003',
    },
  ]
}

function baseMemberships() {
  return [
    {
      id: 101,
      personId: 10,
      role: 1,
      status: 1,
      removedAtUtc: null,
      notes: null,
    },
    {
      id: 202,
      personId: 20,
      role: 1,
      status: 2,
      removedAtUtc: null,
      notes: null,
    },
  ]
}

describe('admin team members state', () => {
  beforeEach(() => {
    vi.resetAllMocks()

    membershipsApi.getTeamMemberships.mockResolvedValue({
      data: baseMemberships(),
    })
    membershipsApi.addPersonToTeam.mockResolvedValue({ data: {} })
    membershipsApi.updateTeamMembershipStatus.mockResolvedValue({ data: {} })
    usersApi.getPeople
      .mockResolvedValueOnce({ data: peopleFixture() })
      .mockResolvedValueOnce({ data: peopleFixture() })
  })

  it('opens a team, loads membership context and filters candidates locally', async () => {
    const state = useAdminTeamMembers()

    await state.openTeamMembers({
      id: 7,
      code: 'KB-01',
      name: 'КБ-01',
    })

    expect(membershipsApi.getTeamMemberships).toHaveBeenCalledWith({
      teamId: 7,
      activeOnly: false,
    })
    expect(usersApi.getPeople).toHaveBeenNthCalledWith(1)
    expect(usersApi.getPeople).toHaveBeenNthCalledWith(2, {
      role: 'EMPLOYEE',
    })
    expect(state.membersDrawerVisible.value).toBe(true)
    expect(state.currentEmployeeMemberships.value.map((item) => item.personId)).toEqual([10])
    expect(state.availableEmployees.value.map((person) => person.id)).toEqual([20, 30])
    expect(state.availableEmployeeActionLabel({ id: 20 })).toBe('Вернуть в команду')

    state.memberSearch.value = 'сидорова'

    expect(state.filteredCurrentEmployeeMemberships.value).toEqual([])
    expect(state.filteredAvailableEmployees.value.map((person) => person.id)).toEqual([30])
  })

  it('reactivates a paused membership instead of creating a duplicate', async () => {
    const state = useAdminTeamMembers()
    await state.openTeamMembers({ id: 7, name: 'Команда' })

    usersApi.getPeople
      .mockResolvedValueOnce({ data: peopleFixture() })
      .mockResolvedValueOnce({ data: peopleFixture() })
    membershipsApi.getTeamMemberships.mockResolvedValueOnce({
      data: [
        { ...baseMemberships()[0] },
        { ...baseMemberships()[1], status: 1 },
      ],
    })

    await state.addEmployeeToTeam(peopleFixture()[1])

    expect(membershipsApi.updateTeamMembershipStatus).toHaveBeenCalledWith(
      202,
      { status: 1 }
    )
    expect(membershipsApi.addPersonToTeam).not.toHaveBeenCalled()
    expect(state.memberNotice.value.message).toContain('снова в составе команды')
  })

  it('creates a membership only for a employee without an existing paused assignment', async () => {
    const state = useAdminTeamMembers()
    await state.openTeamMembers({ id: 7, name: 'Команда' })

    usersApi.getPeople
      .mockResolvedValueOnce({ data: peopleFixture() })
      .mockResolvedValueOnce({ data: peopleFixture() })
    membershipsApi.getTeamMemberships.mockResolvedValueOnce({
      data: baseMemberships(),
    })

    await state.addEmployeeToTeam(peopleFixture()[2])

    expect(membershipsApi.addPersonToTeam).toHaveBeenCalledWith(
      7,
      {
        personId: 30,
        role: 1,
        notes: null,
      }
    )
  })

  it('requires an explicit target and marks removal historically before reloading', async () => {
    const state = useAdminTeamMembers()
    await state.openTeamMembers({ id: 7, name: 'Команда' })

    const membership = baseMemberships()[0]
    state.requestRemoveMember(membership)

    expect(state.memberRemoveConfirmVisible.value).toBe(true)
    expect(state.memberRemoveTarget.value.person.id).toBe(10)

    usersApi.getPeople
      .mockResolvedValueOnce({ data: peopleFixture() })
      .mockResolvedValueOnce({ data: peopleFixture() })
    membershipsApi.getTeamMemberships.mockResolvedValueOnce({
      data: [
        { ...membership, status: 3 },
        baseMemberships()[1],
      ],
    })

    await state.removeEmployeeFromTeam()

    expect(membershipsApi.updateTeamMembershipStatus).toHaveBeenCalledWith(
      101,
      { status: 3 }
    )
    expect(state.memberRemoveConfirmVisible.value).toBe(false)
    expect(state.memberRemoveTarget.value).toBeNull()
    expect(state.memberNotice.value.message).toContain('убран из команды')
  })

  it('ignores a stale membership load after another team is opened', async () => {
    const oldMemberships = deferred()
    const oldPeople = deferred()
    const oldEmployees = deferred()
    const newMemberships = deferred()
    const newPeople = deferred()
    const newEmployees = deferred()

    membershipsApi.getTeamMemberships
      .mockReturnValueOnce(oldMemberships.promise)
      .mockReturnValueOnce(newMemberships.promise)
    usersApi.getPeople
      .mockReset()
      .mockReturnValueOnce(oldPeople.promise)
      .mockReturnValueOnce(oldEmployees.promise)
      .mockReturnValueOnce(newPeople.promise)
      .mockReturnValueOnce(newEmployees.promise)

    const state = useAdminTeamMembers()
    const oldOpen = state.openTeamMembers({ id: 1, name: 'Старая' })
    const newOpen = state.openTeamMembers({ id: 2, name: 'Новая' })

    newMemberships.resolve({
      data: [{ id: 2, personId: 20, role: 1, status: 1, removedAtUtc: null }],
    })
    newPeople.resolve({ data: [peopleFixture()[1]] })
    newEmployees.resolve({ data: [peopleFixture()[1]] })
    await newOpen

    oldMemberships.resolve({
      data: [{ id: 1, personId: 10, role: 1, status: 1, removedAtUtc: null }],
    })
    oldPeople.resolve({ data: [peopleFixture()[0]] })
    oldEmployees.resolve({ data: [peopleFixture()[0]] })
    await oldOpen

    expect(state.membersTeam.value.id).toBe(2)
    expect(state.teamMemberships.value.map((item) => item.id)).toEqual([2])
    expect(state.people.value.map((person) => person.id)).toEqual([20])
  })
})
