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
  skillsApi: {
    getAll: vi.fn(),
  },
  getApiErrorMessage: vi.fn(
    (error, fallback) => error?.message || fallback
  ),
}))

import {
  departmentsApi,
  getApiErrorMessage,
  skillsApi,
} from '@/api'

import {
  useAdminDepartmentSkillsData,
} from '@/composables/admin/department-skills/useAdminDepartmentSkillsData'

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

describe('admin department skills data state', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    getApiErrorMessage.mockImplementation(
      (error, fallback) => error?.message || fallback
    )
    departmentsApi.getAll.mockResolvedValue({ data: [] })
    departmentsApi.getSkills.mockResolvedValue({ data: [] })
    skillsApi.getAll.mockResolvedValue({ data: [] })
  })

  it('loads and sorts departments and skills, then selects the first department', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [
        { id: 2, name: 'Физический', code: 'ФИЗ' },
        { id: 1, name: 'Информатика', code: 'ИТ' },
      ],
    })
    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 20, name: 'Физика' },
        { id: 10, name: 'Алгоритмы' },
      ],
    })

    const state = useAdminDepartmentSkillsData()
    await state.loadBaseData()

    expect(state.departments.value.map((department) => department.id)).toEqual([1, 2])
    expect(state.skills.value.map((skill) => skill.id)).toEqual([10, 20])
    expect(state.departmentId.value).toBe('1')
    expect(state.selectedDepartment.value?.id).toBe(1)
    expect(state.departmentOptions.value[0]).toEqual({
      value: '1',
      label: 'Информатика (ИТ)',
    })
    expect(state.loadingBase.value).toBe(false)
  })

  it('loads assigned skills and derives the available column', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [{ id: 7, name: 'Департамент' }],
    })
    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Алгебра' },
        { id: 2, name: 'Физика' },
        { id: 3, name: 'Химия' },
      ],
    })
    departmentsApi.getSkills.mockResolvedValue({
      data: [
        { id: 2, name: 'Физика' },
      ],
    })

    const state = useAdminDepartmentSkillsData()
    await state.loadBaseData()
    await state.loadAssignedSkills()

    expect(departmentsApi.getSkills).toHaveBeenCalledWith(7)
    expect(state.assignedSkills.value.map((skill) => skill.id)).toEqual([2])
    expect(state.availableSkills.value.map((skill) => skill.id)).toEqual([1, 3])
    expect(state.loadingAssigned.value).toBe(false)
  })

  it('filters and sorts both columns locally without new API reads', async () => {
    departmentsApi.getAll.mockResolvedValue({
      data: [{ id: 5, name: 'Департамент' }],
    })
    skillsApi.getAll.mockResolvedValue({
      data: [
        { id: 1, name: 'Алгебра', description: 'Базовый курс' },
        { id: 2, name: 'Физика', description: 'Лаборатории' },
        { id: 3, name: 'Анализ', description: 'Математика' },
      ],
    })
    departmentsApi.getSkills.mockResolvedValue({
      data: [{ id: 1, name: 'Алгебра', description: 'Базовый курс' }],
    })

    const state = useAdminDepartmentSkillsData()
    await state.loadBaseData()
    await state.loadAssignedSkills()

    state.searchQuery.value = 'а'
    state.sortMode.value = 'name-desc'

    expect(state.filteredAssignedSkills.value.map((skill) => skill.id)).toEqual([1])
    expect(state.filteredAvailableSkills.value.map((skill) => skill.id)).toEqual([2, 3])
    expect(state.filterResultText.value).toBe('Назначено: 1 из 1. Доступно: 2 из 2.')
    expect(state.hasActiveFilters.value).toBe(true)
    expect(departmentsApi.getAll).toHaveBeenCalledTimes(1)
    expect(skillsApi.getAll).toHaveBeenCalledTimes(1)
    expect(departmentsApi.getSkills).toHaveBeenCalledTimes(1)

    state.resetFilters()
    expect(state.hasActiveFilters.value).toBe(false)
  })

  it('ignores stale base and assigned-skill reads when newer refreshes finish first', async () => {
    const departmentsOld = deferred()
    const skillsOld = deferred()
    const departmentsNew = deferred()
    const skillsNew = deferred()
    const assignedOld = deferred()
    const assignedNew = deferred()

    departmentsApi.getAll
      .mockReturnValueOnce(departmentsOld.promise)
      .mockReturnValueOnce(departmentsNew.promise)
    skillsApi.getAll
      .mockReturnValueOnce(skillsOld.promise)
      .mockReturnValueOnce(skillsNew.promise)
    departmentsApi.getSkills
      .mockReturnValueOnce(assignedOld.promise)
      .mockReturnValueOnce(assignedNew.promise)

    const state = useAdminDepartmentSkillsData()
    state.departmentId.value = '2'

    const oldBase = state.loadBaseData()
    const newBase = state.loadBaseData()
    const oldAssigned = state.loadAssignedSkills()
    const newAssigned = state.loadAssignedSkills()

    departmentsNew.resolve({ data: [{ id: 2, name: 'Новый департамент' }] })
    skillsNew.resolve({ data: [{ id: 20, name: 'Новый навык' }] })
    assignedNew.resolve({ data: [{ id: 20, name: 'Новый навык' }] })
    await Promise.all([newBase, newAssigned])

    departmentsOld.resolve({ data: [{ id: 1, name: 'Старый департамент' }] })
    skillsOld.resolve({ data: [{ id: 10, name: 'Старый навык' }] })
    assignedOld.resolve({ data: [{ id: 10, name: 'Старый навык' }] })
    await Promise.all([oldBase, oldAssigned])

    expect(state.departments.value.map((department) => department.id)).toEqual([2])
    expect(state.skills.value.map((skill) => skill.id)).toEqual([20])
    expect(state.assignedSkills.value.map((skill) => skill.id)).toEqual([20])
    expect(state.loading.value).toBe(false)
  })

  it('reports the current read failure through the shared notice state', async () => {
    skillsApi.getAll.mockRejectedValue(new Error('Справочник недоступен'))

    const state = useAdminDepartmentSkillsData()
    await state.loadBaseData()

    expect(state.notice.value).toEqual({
      type: 'error',
      message: 'Справочник недоступен',
    })
    expect(getApiErrorMessage).toHaveBeenCalled()
    expect(state.loadingBase.value).toBe(false)
  })
})
