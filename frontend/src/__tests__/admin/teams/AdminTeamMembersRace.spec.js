import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

const mocks = vi.hoisted(() => ({
  getTeamMemberships: vi.fn(),
  addPersonToTeam: vi.fn(),
  updateTeamMembershipStatus: vi.fn(),
  getPeople: vi.fn(),
  getApiErrorMessage: vi.fn((error, fallback) => error?.message || fallback),
}))

vi.mock('@/api', () => ({
  getApiErrorMessage: mocks.getApiErrorMessage,
  membershipsApi: {
    getTeamMemberships: mocks.getTeamMemberships,
    addPersonToTeam: mocks.addPersonToTeam,
    updateTeamMembershipStatus: mocks.updateTeamMembershipStatus,
  },
  usersApi: {
    getPeople: mocks.getPeople,
  },
}))

import {
  useAdminTeamMembers,
} from '@/composables/admin/teams/useAdminTeamMembers'

function resolvedList(items = []) {
  return Promise.resolve({ data: items })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.getTeamMemberships.mockImplementation(() => resolvedList())
  mocks.getPeople.mockImplementation(() => resolvedList())
  mocks.addPersonToTeam.mockResolvedValue({})
  mocks.updateTeamMembershipStatus.mockResolvedValue({})
})

describe('admin team member mutation context', () => {
  it('does not show add success for a team that is no longer open', async () => {
    let releaseAdd
    mocks.addPersonToTeam.mockImplementation(() => new Promise((resolve) => {
      releaseAdd = () => resolve({})
    }))

    const state = useAdminTeamMembers()
    state.membersTeam.value = { id: 1, code: 'A' }

    const adding = state.addEmployeeToTeam({
      id: 10,
      firstName: 'Иван',
      lastName: 'Иванов',
    })

    await vi.waitFor(() => {
      expect(mocks.addPersonToTeam).toHaveBeenCalledTimes(1)
    })

    state.membersTeam.value = { id: 2, code: 'B' }
    releaseAdd()
    await adding

    expect(state.memberNotice.value.message).toBe('')
  })

  it('does not close a newer remove dialog when an old team mutation finishes', async () => {
    let releaseRemove
    mocks.updateTeamMembershipStatus.mockImplementation(() => new Promise((resolve) => {
      releaseRemove = () => resolve({})
    }))

    const state = useAdminTeamMembers()
    state.membersTeam.value = { id: 1, code: 'A' }
    state.people.value = [{ id: 10, firstName: 'Иван', lastName: 'Иванов' }]

    state.requestRemoveMember({
      id: 50,
      personId: 10,
      role: 1,
      status: 1,
    })

    const removing = state.removeEmployeeFromTeam()

    await vi.waitFor(() => {
      expect(mocks.updateTeamMembershipStatus).toHaveBeenCalledWith(
        50,
        { status: 3 }
      )
    })

    state.membersTeam.value = { id: 2, code: 'B' }
    state.memberRemoveTarget.value = {
      membership: { id: 99, personId: 11 },
      person: { id: 11, firstName: 'Пётр' },
    }
    state.memberRemoveConfirmVisible.value = true

    releaseRemove()
    await removing

    expect(state.memberRemoveConfirmVisible.value).toBe(true)
    expect(state.memberRemoveTarget.value?.membership?.id).toBe(99)
    expect(state.memberNotice.value.message).toBe('')
  })
})
