import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

vi.mock('@/api', () => ({
  departmentsApi: {
    getAll: vi.fn(),
    getSkills: vi.fn(),
  },
  teamsApi: {
    getAll: vi.fn(),
  },
  membershipsApi: {
    getSkillMemberships: vi.fn(),
  },
  mentoringApi: {
    getLoadTypes: vi.fn(),
    getAssignments: vi.fn(),
  },
  usersApi: {
    getPeople: vi.fn(),
  },
  getApiErrorMessage: vi.fn(
    (error, fallback) => error?.message || fallback
  ),
}))

import {
  departmentsApi,
  teamsApi,
  membershipsApi,
  mentoringApi,
  usersApi,
} from '@/api'

import {
  useAdminMentoringAssignmentsData,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentsData'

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

function setupDefaults() {
  departmentsApi.getAll.mockResolvedValue({ data: [] })
  departmentsApi.getSkills.mockResolvedValue({ data: [] })
  teamsApi.getAll.mockResolvedValue({ data: [] })
  membershipsApi.getSkillMemberships.mockResolvedValue({ data: [] })
  mentoringApi.getLoadTypes.mockResolvedValue({ data: [] })
  mentoringApi.getAssignments.mockResolvedValue({ data: [] })
  usersApi.getPeople.mockResolvedValue({ data: [] })
}

describe('admin mentoring assignments data state', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    setupDefaults()
  })

  it('loads base dictionaries and chooses the first department when the current one is unavailable', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [
        { id: 2, name: 'Экономика' },
        { id: 1, name: 'Инженерный' },
      ],
    })
    usersApi.getPeople.mockResolvedValue({
      data: [
        { id: 10, firstName: 'Анна', lastName: 'Иванова', email: 'a@example.assessment' },
      ],
    })
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        { id: 100, role: 1, skillId: 50, personId: 10, status: 1 },
        { id: 200, role: 2, skillId: 50, personId: 10, status: 1 },
      ],
    })
    mentoringApi.getLoadTypes.mockResolvedValue({
      data: [
        { id: 2, name: 'Практика' },
        { id: 1, name: 'Воркшоп' },
      ],
    })

    const state = useAdminMentoringAssignmentsData()
    const loaded = await state.loadBaseData()

    expect(loaded).toBe(true)
    expect(state.departments.value.map((item) => item.id)).toEqual([1, 2])
    expect(state.context.departmentId).toBe('1')
    expect(state.mentorMemberships.value.map((item) => item.id)).toEqual([100])
    expect(state.loadTypes.value.map((item) => item.id)).toEqual([1, 2])
    expect(state.personLabel(10)).toBe('Иванова Анна')
    expect(state.loadingBase.value).toBe(false)
  })

  it('loads department skills/teams and then assignments for the selected org context', async () => {
    const state = useAdminMentoringAssignmentsData()
    state.context.departmentId = '7'
    state.context.level = '3'
    state.context.period = '2'
    state.context.planYear = '2026'

    departmentsApi.getSkills.mockResolvedValue({
      data: [
        { id: 20, name: 'Базы данных' },
        { id: 10, name: 'Алгоритмы' },
      ],
    })
    teamsApi.getAll.mockResolvedValue({
      data: [
        { id: 2, name: 'Команда Б', code: 'B' },
        { id: 1, name: 'Команда А', code: 'A' },
      ],
    })
    mentoringApi.getAssignments.mockResolvedValue({
      data: [
        { id: 500, teamId: 1, skillMembershipId: 100, status: 1 },
      ],
    })

    await state.loadDepartmentContext()

    expect(departmentsApi.getSkills).toHaveBeenCalledWith(7)
    expect(teamsApi.getAll).toHaveBeenCalledWith({ departmentId: 7 })
    expect(mentoringApi.getAssignments).toHaveBeenCalledWith({
      departmentId: 7,
      level: 3,
      period: 2,
      planYear: 2026,
    })
    expect(state.departmentSkills.value.map((item) => item.id)).toEqual([10, 20])
    expect(state.teams.value.map((item) => item.id)).toEqual([1, 2])
    expect(state.assignments.value.map((item) => item.id)).toEqual([500])
  })

  it('filters and summarizes assignments locally without new assignment reads', async () => {
    const state = useAdminMentoringAssignmentsData()

    state.people.value = [
      { id: 1, firstName: 'Анна', lastName: 'Иванова' },
      { id: 2, firstName: 'Борис', lastName: 'Петров' },
    ]
    state.departmentSkills.value = [
      { id: 10, name: 'Java' },
      { id: 20, name: 'SQL' },
    ]
    state.teams.value = [
      { id: 100, name: 'Разработка', code: 'DEV' },
      { id: 200, name: 'Аналитика', code: 'AN' },
    ]
    state.loadTypes.value = [
      { id: 1000, name: 'Воркшоп' },
      { id: 2000, name: 'Практика' },
    ]
    state.mentorMemberships.value = [
      { id: 10000, skillId: 10, personId: 1, role: 1 },
      { id: 20000, skillId: 20, personId: 2, role: 1 },
    ]
    state.assignments.value = [
      {
        id: 1,
        skillMembershipId: 10000,
        teamId: 100,
        loadTypeId: 1000,
        status: 1,
        hoursPerWeek: 4,
        notes: 'Основная нагрузка',
      },
      {
        id: 2,
        skillMembershipId: 20000,
        teamId: 200,
        loadTypeId: 2000,
        status: 2,
        hoursPerWeek: 2,
        notes: 'Черновик',
      },
    ]

    state.mentorFilter.value = '1'
    state.searchQuery.value = 'java'

    expect(state.filteredAssignments.value.map((item) => item.id)).toEqual([1])
    expect(state.summary.value).toEqual({
      assignments: 2,
      active: 1,
      hours: 4,
      mentors: 1,
    })
    expect(mentoringApi.getAssignments).not.toHaveBeenCalled()

    state.resetFilters()
    expect(state.filteredAssignments.value).toHaveLength(2)
  })

  it('ignores an older base refresh that completes after a newer one', async () => {
    const departmentsOld = deferred()
    const peopleOld = deferred()
    const membershipsOld = deferred()
    const loadTypesOld = deferred()
    const departmentsNew = deferred()
    const peopleNew = deferred()
    const membershipsNew = deferred()
    const loadTypesNew = deferred()

    departmentsApi.getAll
      .mockReturnValueOnce(departmentsOld.promise)
      .mockReturnValueOnce(departmentsNew.promise)
    usersApi.getPeople
      .mockReturnValueOnce(peopleOld.promise)
      .mockReturnValueOnce(peopleNew.promise)
    membershipsApi.getSkillMemberships
      .mockReturnValueOnce(membershipsOld.promise)
      .mockReturnValueOnce(membershipsNew.promise)
    mentoringApi.getLoadTypes
      .mockReturnValueOnce(loadTypesOld.promise)
      .mockReturnValueOnce(loadTypesNew.promise)

    const state = useAdminMentoringAssignmentsData()
    const oldLoad = state.loadBaseData()
    const newLoad = state.loadBaseData()

    departmentsNew.resolve({ data: [{ id: 2, name: 'Новый' }] })
    peopleNew.resolve({ data: [{ id: 2, firstName: 'Новый' }] })
    membershipsNew.resolve({ data: [{ id: 2, role: 1 }] })
    loadTypesNew.resolve({ data: [{ id: 2, name: 'Новый тип' }] })
    await newLoad

    departmentsOld.resolve({ data: [{ id: 1, name: 'Старый' }] })
    peopleOld.resolve({ data: [{ id: 1, firstName: 'Старый' }] })
    membershipsOld.resolve({ data: [{ id: 1, role: 1 }] })
    loadTypesOld.resolve({ data: [{ id: 1, name: 'Старый тип' }] })
    await oldLoad

    expect(state.departments.value.map((item) => item.id)).toEqual([2])
    expect(state.people.value.map((item) => item.id)).toEqual([2])
    expect(state.loadTypes.value.map((item) => item.id)).toEqual([2])
    expect(state.loadingBase.value).toBe(false)
  })

  it('ignores stale assignments when a newer period refresh finishes first', async () => {
    const oldAssignments = deferred()
    const newAssignments = deferred()

    mentoringApi.getAssignments
      .mockReturnValueOnce(oldAssignments.promise)
      .mockReturnValueOnce(newAssignments.promise)

    const state = useAdminMentoringAssignmentsData()
    state.context.departmentId = '1'
    state.context.planYear = '2026'

    const oldLoad = state.refreshAssignments()
    state.context.period = '2'
    const newLoad = state.refreshAssignments()

    newAssignments.resolve({ data: [{ id: 2 }] })
    await newLoad
    oldAssignments.resolve({ data: [{ id: 1 }] })
    await oldLoad

    expect(state.assignments.value.map((item) => item.id)).toEqual([2])
    expect(state.loadingAssignments.value).toBe(false)
  })
})
