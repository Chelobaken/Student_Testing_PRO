import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

vi.mock('@/api', () => ({
  usersApi: {
    getPeople: vi.fn(),
  },
  skillsApi: {
    getAll: vi.fn(),
  },
  membershipsApi: {
    getSkillMemberships: vi.fn(),
  },
  getApiErrorMessage: vi.fn(
    (error, fallback) => error?.message || fallback
  ),
}))

import {
  getApiErrorMessage,
  membershipsApi,
  skillsApi,
  usersApi,
} from '@/api'

import {
  useAdminMentorSkillsData,
} from '@/composables/admin/mentor-skills/useAdminMentorSkillsData'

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

describe('admin mentor skills data state', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    getApiErrorMessage.mockImplementation(
      (error, fallback) => error?.message || fallback
    )
    usersApi.getPeople.mockResolvedValue({ data: [] })
    skillsApi.getAll.mockResolvedValue({ data: [] })
    membershipsApi.getSkillMemberships.mockResolvedValue({ data: [] })
  })

  it('loads mentor/admin people, de-duplicates them and selects the first mentor', async () => {
    usersApi.getPeople
      .mockResolvedValueOnce({
        data: [
          {
            id: 2,
            firstName: 'Борис',
            lastName: 'Яковлев',
            email: 'boris@example.assessment',
          },
          {
            id: 1,
            firstName: 'Анна',
            lastName: 'Иванова',
          },
        ],
      })
      .mockResolvedValueOnce({
        data: [
          {
            id: 2,
            firstName: 'Борис',
            lastName: 'Яковлев',
            email: 'admin-copy@example.assessment',
          },
        ],
      })

    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 20, name: 'Физика' },
        { id: 10, name: 'Алгоритмы' },
      ],
    })

    const state = useAdminMentorSkillsData()
    await state.loadBaseData()

    expect(usersApi.getPeople).toHaveBeenNthCalledWith(1, {
      role: 'MENTOR',
    })
    expect(usersApi.getPeople).toHaveBeenNthCalledWith(2, {
      role: 'ADMIN',
    })
    expect(state.mentors.value.map((person) => person.id)).toEqual([1, 2])
    expect(state.skills.value.map((skill) => skill.id)).toEqual([10, 20])
    expect(state.mentorId.value).toBe('1')
    expect(state.mentorOptions.value[1].label).toContain('admin-copy@example.assessment')
    expect(state.loadingBase.value).toBe(false)
  })

  it('derives assigned, paused and available skills for the selected mentor', async () => {
    usersApi.getPeople
      .mockResolvedValueOnce({
        data: [{ id: 7, firstName: 'Ирина', lastName: 'Соколова' }],
      })
      .mockResolvedValueOnce({ data: [] })

    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Алгебра' },
        { id: 2, name: 'Физика' },
        { id: 3, name: 'Химия' },
      ],
    })

    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        { id: 101, personId: 7, skillId: 1, role: 1, status: 1, notes: 'Активно' },
        { id: 102, personId: 7, skillId: 2, role: 1, status: 2, notes: 'Вернуть позже' },
        { id: 103, personId: 7, skillId: 3, role: 2, status: 1 },
        { id: 104, personId: 8, skillId: 3, role: 1, status: 1 },
      ],
    })

    const state = useAdminMentorSkillsData()
    await Promise.all([
      state.loadBaseData(),
      state.loadMemberships(),
    ])

    expect(membershipsApi.getSkillMemberships).toHaveBeenCalledWith({
      activeOnly: true,
    })
    expect(state.assignedSkills.value.map((skill) => skill.id)).toEqual([1])
    expect(state.pausedMentorMemberships.value.map((item) => item.id)).toEqual([102])
    expect(state.availableSkills.value.map((skill) => skill.id)).toEqual([2, 3])
    expect(state.availableSkills.value[0].pausedMembership?.id).toBe(102)
  })

  it('filters and sorts both skill columns locally without new API reads', async () => {
    usersApi.getPeople
      .mockResolvedValueOnce({ data: [{ id: 5, fullName: 'Наставник' }] })
      .mockResolvedValueOnce({ data: [] })
    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Алгебра', description: 'Базовый курс' },
        { id: 2, name: 'Физика', description: 'Лаборатории' },
        { id: 3, name: 'Анализ', description: 'Математика' },
      ],
    })
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        { id: 1, personId: 5, skillId: 1, role: 1, status: 1, notes: 'Первый курс' },
      ],
    })

    const state = useAdminMentorSkillsData()
    await Promise.all([
      state.loadBaseData(),
      state.loadMemberships(),
    ])

    state.searchQuery.value = 'а'
    state.sortMode.value = 'name-desc'

    expect(state.filteredAssignedSkills.value.map((skill) => skill.id)).toEqual([1])
    expect(state.filteredAvailableSkills.value.map((skill) => skill.id)).toEqual([2, 3])
    expect(state.hasActiveFilters.value).toBe(true)
    expect(state.filterResultText.value).toBe('Назначено: 1 из 1. Доступно: 2 из 2.')
    expect(usersApi.getPeople).toHaveBeenCalledTimes(2)
    expect(skillsApi.getAll).toHaveBeenCalledTimes(1)
    expect(membershipsApi.getSkillMemberships).toHaveBeenCalledTimes(1)

    state.resetFilters()
    expect(state.hasActiveFilters.value).toBe(false)
  })

  it('ignores stale base and membership reads when a newer refresh finishes first', async () => {
    const mentorsOld = deferred()
    const adminsOld = deferred()
    const skillsOld = deferred()
    const mentorsNew = deferred()
    const adminsNew = deferred()
    const skillsNew = deferred()
    const membershipsOld = deferred()
    const membershipsNew = deferred()

    usersApi.getPeople
      .mockReturnValueOnce(mentorsOld.promise)
      .mockReturnValueOnce(adminsOld.promise)
      .mockReturnValueOnce(mentorsNew.promise)
      .mockReturnValueOnce(adminsNew.promise)
    skillsApi.getAll
      .mockReturnValueOnce(skillsOld.promise)
      .mockReturnValueOnce(skillsNew.promise)
    membershipsApi.getSkillMemberships
      .mockReturnValueOnce(membershipsOld.promise)
      .mockReturnValueOnce(membershipsNew.promise)

    const state = useAdminMentorSkillsData()
    const oldBase = state.loadBaseData()
    const oldMemberships = state.loadMemberships()
    const newBase = state.loadBaseData()
    const newMemberships = state.loadMemberships()

    mentorsNew.resolve({ data: [{ id: 2, fullName: 'Новый' }] })
    adminsNew.resolve({ data: [] })
    skillsNew.resolve({ data: [{ id: 2, name: 'Новый навык' }] })
    membershipsNew.resolve({
      data: [{ id: 2, personId: 2, skillId: 2, role: 1, status: 1 }],
    })
    await Promise.all([newBase, newMemberships])

    mentorsOld.resolve({ data: [{ id: 1, fullName: 'Старый' }] })
    adminsOld.resolve({ data: [] })
    skillsOld.resolve({ data: [{ id: 1, name: 'Старый навык' }] })
    membershipsOld.resolve({
      data: [{ id: 1, personId: 1, skillId: 1, role: 1, status: 1 }],
    })
    await Promise.all([oldBase, oldMemberships])

    expect(state.mentors.value.map((person) => person.id)).toEqual([2])
    expect(state.skills.value.map((skill) => skill.id)).toEqual([2])
    expect(state.memberships.value.map((membership) => membership.id)).toEqual([2])
    expect(state.loading.value).toBe(false)
  })

  it('reports the current read failure through the shared notice state', async () => {
    skillsApi.getAll.mockRejectedValue(new Error('Справочник недоступен'))

    const state = useAdminMentorSkillsData()
    await state.loadBaseData()

    expect(state.notice.value).toEqual({
      type: 'error',
      message: 'Справочник недоступен',
    })
    expect(getApiErrorMessage).toHaveBeenCalled()
    expect(state.loadingBase.value).toBe(false)
  })
})
