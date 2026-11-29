import {
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  emptyEmployeeLearningContext,
  loadEmployeeLearningContext,
} from '@/utils/employeeLearningContext'

function response(data) {
  return Promise.resolve({ data })
}

function apiFixture() {
  const membershipsApi = {
    getTeamMemberships: vi.fn(() =>
      response([
        {
          id: 1,
          teamId: 10,
          role: 1,
          status: 1,
          removedAtUtc: null,
        },
        {
          id: 2,
          teamId: 20,
          role: 1,
          status: 2,
          removedAtUtc: null,
        },
        {
          id: 3,
          teamId: 30,
          role: 1,
          status: 1,
          removedAtUtc: null,
        },
        {
          id: 4,
          teamId: 40,
          role: 2,
          status: 1,
          removedAtUtc: null,
        },
        {
          id: 5,
          teamId: 50,
          role: 1,
          status: 1,
          removedAtUtc: '2026-09-01T00:00:00Z',
        },
      ])
    ),
    getSkillMembership: vi.fn((id) =>
      response({
        id,
        skillId: {
          500: 50,
          600: 60,
          700: 70,
          800: 80,
        }[id],
      })
    ),
  }

  const teamsApi = {
    getById: vi.fn((id) =>
      response({
        id,
        departmentId: id === 10 ? 100 : 200,
        name: `Команда ${id}`,
      })
    ),
  }

  const departmentsApi = {
    getById: vi.fn((id) =>
      response({
        id,
        name: `Департамент ${id}`,
      })
    ),
  }

  const mentoringApi = {
    getAssignments: vi.fn(({ teamId }) => {
      if (teamId === 10) {
        return response([
          {
            id: 1000,
            teamId: 10,
            skillMembershipId: 500,
            status: 1,
          },
          {
            id: 1001,
            teamId: 10,
            skillMembershipId: 501,
            status: 2,
          },
        ])
      }

      return response([
        {
          id: 3000,
          teamId: 30,
          skillMembershipId: 600,
          status: 1,
        },
      ])
    }),
    getEnrollments: vi.fn(({ teamMembershipId }) => {
      if (teamMembershipId === 1) {
        return response([
          {
            id: 101,
            mentoringAssignmentId: 2000,
            teamMembershipId: 1,
            status: 2,
            removedAtUtc: null,
          },
          {
            id: 102,
            mentoringAssignmentId: 2001,
            teamMembershipId: 1,
            status: 3,
            removedAtUtc: '2026-09-02T00:00:00Z',
          },
        ])
      }

      return response([
        {
          id: 301,
          mentoringAssignmentId: 3001,
          teamMembershipId: 3,
          status: 1,
          removedAtUtc: null,
        },
        {
          id: 302,
          mentoringAssignmentId: 3002,
          teamMembershipId: 3,
          status: 2,
          removedAtUtc: '2026-09-03T00:00:00Z',
        },
      ])
    }),
    getAssignment: vi.fn((id) => {
      if (id === 2000) {
        return response({
          id,
          teamId: 10,
          skillMembershipId: 700,
          status: 1,
        })
      }

      if (id === 3001) {
        return response({
          id,
          teamId: 30,
          skillMembershipId: 800,
          status: 2,
        })
      }

      return response(null)
    }),
  }

  const skillsApi = {
    getById: vi.fn((id) =>
      response({
        id,
        name: `Навык ${id}`,
      })
    ),
  }

  return {
    membershipsApi,
    teamsApi,
    departmentsApi,
    mentoringApi,
    skillsApi,
  }
}

describe('employee learning context', () => {
  it('matches active public-learning membership, assignment and enrollment rules', async () => {
    const apis = apiFixture()

    const context = await loadEmployeeLearningContext({
      personId: 77,
      ...apis,
    })

    expect(
      context.memberships.map((item) => item.id)
    ).toEqual([1, 3])

    expect(
      context.teams.map((item) => item.id)
    ).toEqual([10, 30])

    expect(
      context.departments.map((item) => item.id)
    ).toEqual([100, 200])

    expect(
      context.enrollments.map((item) => item.id)
    ).toEqual([101, 301])

    expect(
      context.assignments.map((item) => item.id)
    ).toEqual([1000, 3000, 2000])

    expect(
      context.skills.map((item) => item.id)
    ).toEqual([50, 60, 70])

    expect(
      apis.membershipsApi.getTeamMemberships
    ).toHaveBeenCalledWith({
      personId: 77,
      status: 1,
      activeOnly: true,
    })

    expect(
      apis.mentoringApi.getAssignments
    ).toHaveBeenCalledWith({
      teamId: 10,
      status: 1,
    })
    expect(
      apis.mentoringApi.getAssignments
    ).toHaveBeenCalledWith({
      teamId: 30,
      status: 1,
    })

    expect(
      apis.membershipsApi.getSkillMembership
    ).not.toHaveBeenCalledWith(800)
    expect(
      apis.skillsApi.getById
    ).not.toHaveBeenCalledWith(80)
  })

  it('returns an empty context for an invalid person id without API calls', async () => {
    const apis = apiFixture()

    const context = await loadEmployeeLearningContext({
      personId: null,
      ...apis,
    })

    expect(context).toEqual(
      emptyEmployeeLearningContext()
    )
    expect(
      apis.membershipsApi.getTeamMemberships
    ).not.toHaveBeenCalled()
  })

  it('does not refetch an enrolled assignment already loaded for the employee team', async () => {
    const apis = apiFixture()

    apis.mentoringApi.getEnrollments.mockImplementation(
      ({ teamMembershipId }) => {
        if (teamMembershipId === 1) {
          return response([
            {
              id: 101,
              mentoringAssignmentId: 1000,
              teamMembershipId: 1,
              status: 1,
              removedAtUtc: null,
            },
          ])
        }

        return response([])
      }
    )

    await loadEmployeeLearningContext({
      personId: 77,
      ...apis,
    })

    expect(
      apis.mentoringApi.getAssignment
    ).not.toHaveBeenCalledWith(1000)
  })

  it('starts team, assignment-list and enrollment branches before team details resolve', async () => {
    let resolveTeam

    const waitingTeam = new Promise((resolve) => {
      resolveTeam = resolve
    })

    const membershipsApi = {
      getTeamMemberships: vi.fn(() =>
        response([
          {
            id: 1,
            teamId: 10,
            role: 1,
            status: 1,
            removedAtUtc: null,
          },
        ])
      ),
      getSkillMembership: vi.fn(() =>
        response({
          id: 500,
          skillId: 50,
        })
      ),
    }

    const teamsApi = {
      getById: vi.fn(() => waitingTeam),
    }

    const departmentsApi = {
      getById: vi.fn((id) =>
        response({
          id,
          name: `Департамент ${id}`,
        })
      ),
    }

    const mentoringApi = {
      getAssignments: vi.fn(() =>
        response([
          {
            id: 1000,
            teamId: 10,
            skillMembershipId: 500,
            status: 1,
          },
        ])
      ),
      getEnrollments: vi.fn(() => response([])),
      getAssignment: vi.fn(),
    }

    const skillsApi = {
      getById: vi.fn((id) =>
        response({
          id,
          name: `Навык ${id}`,
        })
      ),
    }

    const pending = loadEmployeeLearningContext({
      personId: 77,
      membershipsApi,
      teamsApi,
      departmentsApi,
      mentoringApi,
      skillsApi,
    })

    await Promise.resolve()
    await Promise.resolve()

    expect(teamsApi.getById).toHaveBeenCalledWith(10)
    expect(mentoringApi.getAssignments).toHaveBeenCalledWith({
      teamId: 10,
      status: 1,
    })
    expect(mentoringApi.getEnrollments).toHaveBeenCalledWith({
      teamMembershipId: 1,
    })

    resolveTeam({
      data: {
        id: 10,
        departmentId: 100,
        name: 'Команда 10',
      },
    })

    await expect(pending).resolves.toMatchObject({
      teams: [{ id: 10 }],
      assignments: [{ id: 1000 }],
      skills: [{ id: 50 }],
    })
  })

})
