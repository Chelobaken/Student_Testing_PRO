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
  },
  teamsApi: {
    getAll: vi.fn(),
  },
  getApiErrorMessage: vi.fn(
    (error, fallback) => error?.message || fallback
  ),
}))

import {
  departmentsApi,
  getApiErrorMessage,
  teamsApi,
} from '@/api'

import {
  useAdminTeamsData,
} from '@/composables/admin/teams/useAdminTeamsData'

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

describe('admin teams data state', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    departmentsApi.getAll.mockResolvedValue({ data: [] })
    teamsApi.getAll.mockResolvedValue({ data: [] })
  })

  it('loads departments and teams and keeps presentation helpers on the data boundary', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [
        { id: 2, name: 'Инженерный' },
        { id: 1, name: 'Физико-математический' },
      ],
    })
    teamsApi.getAll.mockResolvedValue({
      data: [
        { id: 10, name: 'Команда Б', code: 'B-01', departmentId: 2 },
        { id: 20, name: 'Команда А', code: 'A-01', departmentId: 1 },
      ],
    })

    const state = useAdminTeamsData()
    await state.loadData()

    expect(state.departmentOptions.value.map((option) => option.value)).toEqual(['2', '1'])
    expect(state.departmentName(1)).toBe('Физико-математический')
    expect(state.filteredTeams.value.map((team) => team.id)).toEqual([20, 10])
    expect(state.loading.value).toBe(false)
  })

  it('combines search, department filter and sort locally without new API reads', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'ИТ' },
        { id: 2, name: 'Экономика' },
      ],
    })
    teamsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Разработка', code: 'DEV-02', departmentId: 1 },
        { id: 2, name: 'Аналитика', code: 'AN-01', departmentId: 1 },
        { id: 3, name: 'Финансы', code: 'FIN-01', departmentId: 2 },
      ],
    })

    const state = useAdminTeamsData()
    await state.loadData()

    state.departmentFilter.value = '1'
    state.searchQuery.value = 'а'
    state.sortMode.value = 'code-asc'

    expect(state.filteredTeams.value.map((team) => team.id)).toEqual([2, 1])
    expect(state.hasActiveFilters.value).toBe(true)
    expect(departmentsApi.getAll).toHaveBeenCalledTimes(1)
    expect(teamsApi.getAll).toHaveBeenCalledTimes(1)

    state.resetFilters()

    expect(state.hasActiveFilters.value).toBe(false)
    expect(state.filteredTeams.value.map((team) => team.id)).toEqual([2, 1, 3])
  })

  it('sorts by department label with team name as a stable secondary key', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Биология' },
        { id: 2, name: 'Архитектура' },
      ],
    })
    teamsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Бета', code: 'B', departmentId: 1 },
        { id: 2, name: 'Гамма', code: 'C', departmentId: 2 },
        { id: 3, name: 'Альфа', code: 'A', departmentId: 2 },
      ],
    })

    const state = useAdminTeamsData()
    await state.loadData()
    state.sortMode.value = 'department-asc'

    expect(state.filteredTeams.value.map((team) => team.id)).toEqual([3, 2, 1])
  })

  it('ignores stale data when a newer refresh finishes first', async () => {
    const departmentsOld = deferred()
    const teamsOld = deferred()
    const departmentsNew = deferred()
    const teamsNew = deferred()

    departmentsApi.getAll
      .mockReturnValueOnce(departmentsOld.promise)
      .mockReturnValueOnce(departmentsNew.promise)
    teamsApi.getAll
      .mockReturnValueOnce(teamsOld.promise)
      .mockReturnValueOnce(teamsNew.promise)

    const state = useAdminTeamsData()
    const oldLoad = state.loadData()
    const newLoad = state.loadData()

    departmentsNew.resolve({ data: [{ id: 2, name: 'Новый департамент' }] })
    teamsNew.resolve({ data: [{ id: 2, name: 'Новая команда', code: 'NEW', departmentId: 2 }] })
    await newLoad

    departmentsOld.resolve({ data: [{ id: 1, name: 'Старый департамент' }] })
    teamsOld.resolve({ data: [{ id: 1, name: 'Старая команда', code: 'OLD', departmentId: 1 }] })
    await oldLoad

    expect(state.departments.value.map((department) => department.id)).toEqual([2])
    expect(state.teams.value.map((team) => team.id)).toEqual([2])
    expect(state.loading.value).toBe(false)
  })

  it('reports only the current load failure through the existing notice state', async () => {
    teamsApi.getAll.mockRejectedValue(new Error('Сеть недоступна'))

    const state = useAdminTeamsData()
    await state.loadData()

    expect(state.notice.value).toEqual({
      type: 'error',
      message: 'Сеть недоступна',
    })
    expect(getApiErrorMessage).toHaveBeenCalled()
    expect(state.loading.value).toBe(false)
  })
})
