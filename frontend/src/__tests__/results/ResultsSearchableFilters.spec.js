import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'
import {
  flushPromises,
  shallowMount,
} from '@vue/test-utils'

const state = vi.hoisted(() => ({
  auth: {
    isEmployee: true,
    isMentor: true,
    isAdmin: false,
    isEmployeeMode: false,
    isMentorMode: true,
    isAdminMode: false,
  },
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => state.auth,
}))

vi.mock('@/api', () => ({
  getApiErrorMessage: (_error, fallback) => fallback,
  articlesApi: {
    getAll: vi.fn(),
    getAssessments: vi.fn(),
  },
  skillsApi: {
    getAll: vi.fn(),
  },
  resultsApi: {
    getEmployeeSkills: vi.fn(),
    getEmployeeData: vi.fn(),
    getMentorSkills: vi.fn(),
    getMentorArticles: vi.fn(),
    getMentorAssessments: vi.fn(),
    getMentorTeams: vi.fn(),
    getMentorEmployees: vi.fn(),
    getMentorData: vi.fn(),
  },
}))

import { resultsApi } from '@/api'
import ResultsView from '@/views/results/ResultsView.vue'

// Only the filter controls are stubbed: their props, labels, selected
// values and emitted change events remain observable at the view boundary.
const UiSelectStub = {
  name: 'UiSelect',
  props: {
    modelValue: { default: null },
    label: { type: String, default: '' },
    options: { type: Array, default: () => [] },
    filter: { type: Boolean, default: false },
    filterPlaceholder: { type: String, default: '' },
    optionLabel: { type: [String, Function], default: 'label' },
    optionValue: { type: [String, Function], default: 'value' },
    placeholder: { type: String, default: '' },
    disabled: { type: Boolean, default: false },
  },
  emits: ['update:modelValue', 'change'],
  template: '<div class="select-stub" />',
}

function mountResults() {
  return shallowMount(ResultsView, {
    global: {
      stubs: {
        ResultsPageShell: {
          template: '<div><slot name="actions" /><slot /></div>',
        },
        UiCard: {
          template: '<section><slot /></section>',
        },
        UiSelect: UiSelectStub,
      },
    },
  })
}

function selectFor(wrapper, label) {
  const select = wrapper
    .findAllComponents(UiSelectStub)
    .find((candidate) => candidate.props('label') === label)

  expect(select, `Missing results filter: ${label}`).toBeTruthy()
  return select
}

async function selectValue(wrapper, label, value) {
  const select = selectFor(wrapper, label)
  select.vm.$emit('update:modelValue', value)
  await wrapper.vm.$nextTick()
  select.vm.$emit('change', { value })
  await flushPromises()
}

describe('ResultsView searchable catalogs', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    Object.assign(state.auth, {
      isEmployee: true,
      isMentor: true,
      isAdmin: false,
      isEmployeeMode: false,
      isMentorMode: true,
      isAdminMode: false,
    })

    resultsApi.getMentorSkills.mockResolvedValue({
      data: [{ id: 17, name: 'Математика' }],
    })
    resultsApi.getMentorArticles.mockResolvedValue({
      data: [{ id: 23, title: 'Статья' }],
    })
    resultsApi.getMentorAssessments.mockResolvedValue({
      data: [{ id: 31, title: 'Ассессмент' }],
    })
    resultsApi.getMentorTeams.mockResolvedValue({
      data: [{ id: 47, name: 'Команда А' }],
    })
    resultsApi.getMentorEmployees.mockResolvedValue({
      data: [{ id: 59, fullName: 'Анна Иванова' }],
    })
    resultsApi.getEmployeeSkills.mockResolvedValue({
      data: [{ id: 17, name: 'Математика' }],
    })
    resultsApi.getEmployeeData.mockResolvedValue({
      data: { stats: { total: 0, right: 0, percent: 0 }, attempts: [] },
    })
  })

  it('offers local search without changing the mentor filter cascade', async () => {
    const wrapper = mountResults()
    await flushPromises()

    for (const [label, placeholder] of [
      ['Навык', 'Поиск по навыкам'],
      ['Команда', 'Поиск по командам'],
      ['Сотрудник', 'Поиск по сотрудникам'],
    ]) {
      const select = selectFor(wrapper, label)
      expect(select.props('filter')).toBe(true)
      expect(select.props('filterPlaceholder')).toBe(placeholder)
    }

    expect(selectFor(wrapper, 'Команда').props('disabled')).toBe(true)
    expect(selectFor(wrapper, 'Сотрудник').props('disabled')).toBe(true)
    expect(resultsApi.getMentorArticles).not.toHaveBeenCalled()

    await selectValue(wrapper, 'Навык', 17)
    expect(resultsApi.getMentorArticles).toHaveBeenCalledWith(
      17,
      expect.objectContaining({ signal: expect.any(Object) })
    )
    expect(selectFor(wrapper, 'Статья').props('options')).toEqual([
      { id: 23, title: 'Статья' },
    ])

    await selectValue(wrapper, 'Статья', 23)
    expect(resultsApi.getMentorAssessments).toHaveBeenCalledWith(
      23,
      expect.objectContaining({ signal: expect.any(Object) })
    )

    await selectValue(wrapper, 'Ассессмент', 31)
    expect(resultsApi.getMentorTeams).toHaveBeenCalledWith(
      31,
      expect.objectContaining({ signal: expect.any(Object) })
    )
    expect(selectFor(wrapper, 'Команда').props('options')).toEqual([
      { id: 47, name: 'Команда А' },
    ])

    await selectValue(wrapper, 'Команда', 47)
    expect(resultsApi.getMentorEmployees).toHaveBeenCalledWith(
      47,
      expect.objectContaining({ signal: expect.any(Object) })
    )
    expect(selectFor(wrapper, 'Сотрудник').props('options')).toEqual([
      { id: 59, fullName: 'Анна Иванова' },
    ])
    expect(resultsApi.getMentorData).not.toHaveBeenCalled()

    wrapper.unmount()
  })

  it('keeps the employee skill filter searchable without exposing mentor filters', async () => {
    Object.assign(state.auth, {
      isEmployeeMode: true,
      isMentorMode: false,
    })
    const wrapper = mountResults()
    await flushPromises()

    const skill = selectFor(wrapper, 'Навык')
    expect(skill.props('filter')).toBe(true)
    expect(skill.props('filterPlaceholder')).toBe('Поиск по навыкам')
    expect(wrapper.findAllComponents(UiSelectStub)).toHaveLength(2)
    expect(resultsApi.getMentorSkills).not.toHaveBeenCalled()

    await selectValue(wrapper, 'Навык', 17)
    expect(resultsApi.getEmployeeData).toHaveBeenLastCalledWith(
      { skillId: 17 },
      expect.objectContaining({ signal: expect.any(Object) })
    )
    expect(resultsApi.getMentorData).not.toHaveBeenCalled()

    wrapper.unmount()
  })
})
