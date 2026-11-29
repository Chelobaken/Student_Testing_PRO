import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

vi.mock('@/api', () => ({
  skillsApi: {
    getAll: vi.fn(),
  },
  getApiErrorMessage: vi.fn(
    (error, fallback) => error?.message || fallback
  ),
}))

import {
  getApiErrorMessage,
  skillsApi,
} from '@/api'

import {
  useAdminSkillsData,
} from '@/composables/admin/skills/useAdminSkillsData'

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

describe('admin skills data state', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    skillsApi.getAll.mockResolvedValue({ data: [] })
  })

  it('loads skills and sorts them by name by default', async () => {
    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 2, name: 'Экономика', description: null },
        { id: 1, name: 'Информатика', description: 'ИТ' },
      ],
    })

    const state = useAdminSkillsData()
    await state.loadSkills()

    expect(state.filteredSkills.value.map((skill) => skill.id)).toEqual([1, 2])
    expect(state.filterResultText.value).toBe('Показано: 2 из 2')
    expect(state.loading.value).toBe(false)
  })

  it('combines search, description filter and sort locally without new API reads', async () => {
    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Информатика', description: 'Разработка' },
        { id: 2, name: 'Экономика', description: '' },
        { id: 3, name: 'Инженерия', description: 'Проектирование' },
      ],
    })

    const state = useAdminSkillsData()
    await state.loadSkills()

    state.descriptionFilter.value = 'with-description'
    state.searchQuery.value = 'ин'
    state.sortMode.value = 'name-desc'

    expect(state.filteredSkills.value.map((skill) => skill.id)).toEqual([1, 3])
    expect(state.hasActiveFilters.value).toBe(true)
    expect(skillsApi.getAll).toHaveBeenCalledTimes(1)

    state.resetFilters()

    expect(state.hasActiveFilters.value).toBe(false)
    expect(state.filteredSkills.value.map((skill) => skill.id)).toEqual([3, 1, 2])
  })

  it('ignores stale refresh data when a newer request finishes first', async () => {
    const oldRequest = deferred()
    const newRequest = deferred()

    skillsApi.getAll
      .mockReturnValueOnce(oldRequest.promise)
      .mockReturnValueOnce(newRequest.promise)

    const state = useAdminSkillsData()
    const oldLoad = state.loadSkills()
    const newLoad = state.loadSkills()

    newRequest.resolve({
      data: [{ id: 2, name: 'Новый' }],
    })
    await newLoad

    oldRequest.resolve({
      data: [{ id: 1, name: 'Старый' }],
    })
    await oldLoad

    expect(state.skills.value.map((skill) => skill.id)).toEqual([2])
    expect(state.loading.value).toBe(false)
  })

  it('reports the current load failure through the existing notice state', async () => {
    skillsApi.getAll.mockRejectedValue(
      new Error('Сеть недоступна')
    )

    const state = useAdminSkillsData()
    await state.loadSkills()

    expect(state.notice.value).toEqual({
      type: 'error',
      message: 'Сеть недоступна',
    })
    expect(getApiErrorMessage).toHaveBeenCalled()
    expect(state.loading.value).toBe(false)
  })
})
