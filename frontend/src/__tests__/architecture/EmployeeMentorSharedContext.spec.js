import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  createLearningContextCache,
  invalidateAllLearningContextCaches,
} from '@/utils/learningContextCache'

import {
  loadEmployeeLearningContext,
} from '@/utils/employeeLearningContext'

import {
  loadMentorSkillContext,
} from '@/utils/mentorSkillContext'

function result(data) {
  return Promise.resolve({ data })
}

beforeEach(() => invalidateAllLearningContextCaches())

describe('shared Employee/Mentor data loading', () => {
  it('shares a complete employee graph between Profile and Skills', async () => {
    const cache = createLearningContextCache()
    const apis = {
      membershipsApi: {
        getTeamMemberships: vi.fn(() => result([
          { id: 11, teamId: 4, role: 1, status: 1 },
        ])),
        getSkillMembership: vi.fn(() => result({ id: 31, skillId: 41 })),
      },
      teamsApi: {
        getById: vi.fn(() => result({ id: 4, departmentId: 5, name: 'Team' })),
      },
      departmentsApi: {
        getById: vi.fn(() => result({ id: 5, name: 'Department' })),
      },
      mentoringApi: {
        getAssignments: vi.fn(() => result([
          { id: 21, teamId: 4, skillMembershipId: 31, status: 1 },
        ])),
        getEnrollments: vi.fn(() => result([])),
      },
      skillsApi: {
        getById: vi.fn(() => result({ id: 41, name: 'Algorithms' })),
      },
    }

    const args = { personId: 77, ...apis, cache }
    const [profile, skills] = await Promise.all([
      loadEmployeeLearningContext(args),
      loadEmployeeLearningContext(args),
    ])

    expect(profile.skills).toEqual(skills.skills)
    expect(profile.skills.map((skill) => skill.id)).toEqual([41])
    expect(apis.membershipsApi.getTeamMemberships).toHaveBeenCalledTimes(1)
    expect(apis.teamsApi.getById).toHaveBeenCalledTimes(1)
    expect(apis.departmentsApi.getById).toHaveBeenCalledTimes(1)
    expect(apis.mentoringApi.getAssignments).toHaveBeenCalledTimes(1)
    expect(apis.skillsApi.getById).toHaveBeenCalledTimes(1)

    await loadEmployeeLearningContext(args)
    expect(apis.membershipsApi.getTeamMemberships).toHaveBeenCalledTimes(1)
  })

  it('shares mentor memberships and one skill catalog across screens', async () => {
    const cache = createLearningContextCache()
    const authStore = { personId: 77, isAdminMode: false }
    const membershipsApi = {
      getSkillMemberships: vi.fn(() => result([
        { id: 3, personId: 77, skillId: 41, role: 1, status: 1 },
        { id: 4, personId: 77, skillId: 42, role: 1, status: 2 },
      ])),
    }
    const skillsApi = {
      getAll: vi.fn(() => result([
        { id: 41, name: 'Algorithms' },
        { id: 42, name: 'Databases' },
        { id: 99, name: 'Not assigned' },
      ])),
    }
    const args = { authStore, membershipsApi, skillsApi, cache }

    const [first, second] = await Promise.all([
      loadMentorSkillContext(args),
      loadMentorSkillContext(args),
    ])

    expect(first).toEqual(second)
    expect(first.memberships.map((item) => item.id)).toEqual([3, 4])
    expect(first.skills.map((item) => item.id)).toEqual([41, 42])
    expect(membershipsApi.getSkillMemberships).toHaveBeenCalledTimes(1)
    expect(skillsApi.getAll).toHaveBeenCalledTimes(1)

    await loadMentorSkillContext(args)
    expect(membershipsApi.getSkillMemberships).toHaveBeenCalledTimes(1)
  })
})
