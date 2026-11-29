import { ref } from 'vue'

import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

const api = vi.hoisted(() => ({
  articlesAll: vi.fn(),
  assignments: vi.fn(),
  articleAssignments: vi.fn(),
  teamById: vi.fn(),
}))

vi.mock('@/api', () => ({
  articlesApi: { getAll: api.articlesAll },
  mentoringApi: {
    getAssignments: api.assignments,
    getArticleAssignments: api.articleAssignments,
  },
  teamsApi: { getById: api.teamById },
}))

import { useCourseVersionUsage } from '@/composables/course-templates/useCourseVersionUsage'

beforeEach(() => {
  vi.clearAllMocks()
  api.teamById.mockImplementation((id) => Promise.resolve({ data: { id, name: `Команда-${id}` } }))
  api.articleAssignments.mockResolvedValue({ data: [] })
})

describe('course version usage', () => {
  it('counts version articles and lists the teams a version is issued to', async () => {
    api.articlesAll.mockImplementation(({ courseVersionId }) =>
      Promise.resolve({ data: courseVersionId === 1 ? [{ id: 9 }, { id: 10 }] : [] })
    )
    api.assignments.mockResolvedValue({
      data: [
        { id: 50, teamId: 3, courseVersionId: 1, status: 1, planYear: 2026, period: 1 },
        { id: 51, teamId: 4, courseVersionId: 2, status: 2, planYear: 2026, period: 2 },
        { id: 52, teamId: 5, courseVersionId: null, status: 1, planYear: 2026, period: 1 },
      ],
    })

    const usage = useCourseVersionUsage({
      versions: ref([{ id: 1 }, { id: 2 }]),
      selectedMembership: ref({ id: 7 }),
    })

    await usage.loadUsage()

    expect(api.assignments).toHaveBeenCalledWith({ skillMembershipId: 7 })
    expect(usage.usageOf(1)).toEqual({
      articleCount: 2,
      teams: ['Команда-3 (2026/2027, 1 сем.)'],
      emptyForTeams: [],
    })
    // Черновик нагрузки не считается: предупреждение только для активных команд.
    expect(usage.usageOf(2)).toEqual({
      articleCount: 0,
      teams: ['Команда-4 (2026/2027, 2 сем., черновик)'],
      emptyForTeams: [],
    })
  })

  it('warns when an active team gets an empty version, unless articles are assigned separately', async () => {
    api.articlesAll.mockResolvedValue({ data: [] })
    api.assignments.mockResolvedValue({
      data: [
        { id: 60, teamId: 3, courseVersionId: 1, status: 1, planYear: 2026, period: 1 },
        { id: 61, teamId: 4, courseVersionId: 1, status: 1, planYear: 2026, period: 1 },
      ],
    })
    api.articleAssignments.mockImplementation(({ mentoringAssignmentId }) =>
      Promise.resolve({ data: mentoringAssignmentId === 61 ? [{ id: 1, status: 1 }] : [] })
    )

    const usage = useCourseVersionUsage({
      versions: ref([{ id: 1 }]),
      selectedMembership: ref({ id: 7 }),
    })

    await usage.loadUsage()

    expect(usage.usageOf(1).emptyForTeams).toEqual(['Команда-3'])
    expect(usage.usageOf(1).teams[1]).toContain('назначено статей отдельно: 1')
  })

  it('degrades to an unknown article count when a request fails', async () => {
    api.articlesAll.mockRejectedValue(new Error('offline'))
    api.assignments.mockResolvedValue({ data: [] })

    const usage = useCourseVersionUsage({
      versions: ref([{ id: 1 }]),
      selectedMembership: ref({ id: 7 }),
    })

    await usage.loadUsage()

    expect(usage.usageOf(1)).toEqual({ articleCount: null, teams: [], emptyForTeams: [] })
  })
})
