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
    isEmployeeMode: true,
    isMentorMode: false,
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

import {
  resultsApi,
} from '@/api'
import ResultsView from '@/views/results/ResultsView.vue'

function emptyEmployeeResult() {
  return {
    data: {
      stats: {
        total: 0,
        right: 0,
        percent: 0,
      },
      attempts: [],
    },
  }
}

describe('multi-role results mode', () => {
  beforeEach(() => {
    vi.clearAllMocks()

    Object.assign(state.auth, {
      isEmployee: true,
      isMentor: true,
      isAdmin: false,
      isEmployeeMode: true,
      isMentorMode: false,
      isAdminMode: false,
    })

    resultsApi.getEmployeeSkills.mockResolvedValue({
      data: [],
    })
    resultsApi.getEmployeeData.mockResolvedValue(
      emptyEmployeeResult()
    )
    resultsApi.getMentorSkills.mockResolvedValue({
      data: [],
    })
  })

  it('uses employee results APIs in employee mode even when MENTOR role also exists', async () => {
    const wrapper = shallowMount(ResultsView)

    await flushPromises()

    expect(
      resultsApi.getEmployeeSkills
    ).toHaveBeenCalledTimes(1)
    expect(
      resultsApi.getEmployeeData
    ).toHaveBeenCalledTimes(1)
    expect(
      resultsApi.getMentorSkills
    ).not.toHaveBeenCalled()

    wrapper.unmount()
  })

  it('uses mentor results APIs after switching the same account to mentor mode', async () => {
    Object.assign(state.auth, {
      isEmployeeMode: false,
      isMentorMode: true,
      isAdminMode: false,
    })

    const wrapper = shallowMount(ResultsView)

    await flushPromises()

    expect(
      resultsApi.getMentorSkills
    ).toHaveBeenCalledTimes(1)
    expect(
      resultsApi.getEmployeeSkills
    ).not.toHaveBeenCalled()
    expect(
      resultsApi.getEmployeeData
    ).not.toHaveBeenCalled()

    wrapper.unmount()
  })
})
