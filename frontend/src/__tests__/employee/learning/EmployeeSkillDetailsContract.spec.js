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
  route: {
    params: {
      skillId: '7',
    },
    query: {},
  },
  auth: {
    isEmployee: true,
    isMentor: false,
    isAdmin: false,
    isEmployeeMode: true,
    isMentorMode: false,
    isAdminMode: false,
  },
}))

vi.mock('vue-router', () => ({
  useRoute: () => state.route,
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => state.auth,
}))

vi.mock('@/api', () => ({
  getApiErrorMessage: (
    _error,
    fallback
  ) => fallback,
  isApiNotFound: (error) =>
    Number(error?.response?.status) === 404,
  learningApi: {
    getSkill: vi.fn(),
  },
  skillsApi: {
    getById: vi.fn(),
  },
}))

import {
  learningApi,
  skillsApi,
} from '@/api'
import SkillDetailsView from '@/views/skills/SkillDetailsView.vue'

describe('skill details API selection', () => {
  beforeEach(() => {
    vi.clearAllMocks()

    state.route.params.skillId = '7'
    state.route.query = {}

    Object.assign(state.auth, {
      isEmployee: true,
      isMentor: false,
      isAdmin: false,
      isEmployeeMode: true,
      isMentorMode: false,
      isAdminMode: false,
    })

    learningApi.getSkill.mockResolvedValue({
      data: {
        id: 7,
        name: 'Базы данных',
      },
    })
    skillsApi.getById.mockResolvedValue({
      data: {
        id: 7,
        name: 'Базы данных',
      },
    })
  })

  it('uses public learning API for a pure employee context', async () => {
    const wrapper = shallowMount(
      SkillDetailsView
    )

    await flushPromises()

    expect(
      learningApi.getSkill
    ).toHaveBeenCalledTimes(1)
    expect(
      learningApi.getSkill
    ).toHaveBeenCalledWith(
      7,
      {
        signal:
          expect.any(AbortSignal),
      }
    )
    expect(
      skillsApi.getById
    ).not.toHaveBeenCalled()

    wrapper.unmount()
  })

  it.each([
    {
      role: 'mentor',
      auth: {
        isEmployee: false,
        isMentor: true,
        isAdmin: false,
        isEmployeeMode: false,
        isMentorMode: true,
        isAdminMode: false,
      },
    },
    {
      role: 'admin',
      auth: {
        isEmployee: false,
        isMentor: false,
        isAdmin: true,
        isEmployeeMode: false,
        isMentorMode: false,
        isAdminMode: true,
      },
    },
  ])('uses management API for $role context', async ({ auth }) => {
    Object.assign(state.auth, auth)

    const wrapper = shallowMount(
      SkillDetailsView
    )

    await flushPromises()

    expect(
      skillsApi.getById
    ).toHaveBeenCalledTimes(1)
    expect(
      skillsApi.getById
    ).toHaveBeenCalledWith(
      7,
      {
        signal:
          expect.any(AbortSignal),
      }
    )
    expect(
      learningApi.getSkill
    ).not.toHaveBeenCalled()

    wrapper.unmount()
  })

  it('uses employee API for a EMPLOYEE + MENTOR account in employee mode', async () => {
    Object.assign(state.auth, {
      isEmployee: true,
      isMentor: true,
      isAdmin: false,
      isEmployeeMode: true,
      isMentorMode: false,
      isAdminMode: false,
    })

    const wrapper = shallowMount(
      SkillDetailsView
    )

    await flushPromises()

    expect(
      learningApi.getSkill
    ).toHaveBeenCalledWith(
      7,
      {
        signal:
          expect.any(AbortSignal),
      }
    )
    expect(
      skillsApi.getById
    ).not.toHaveBeenCalled()

    wrapper.unmount()
  })

  it('uses management API for a EMPLOYEE + MENTOR account in mentor mode', async () => {
    Object.assign(state.auth, {
      isEmployee: true,
      isMentor: true,
      isAdmin: false,
      isEmployeeMode: false,
      isMentorMode: true,
      isAdminMode: false,
    })

    const wrapper = shallowMount(
      SkillDetailsView
    )

    await flushPromises()

    expect(
      skillsApi.getById
    ).toHaveBeenCalledWith(
      7,
      {
        signal:
          expect.any(AbortSignal),
      }
    )
    expect(
      learningApi.getSkill
    ).not.toHaveBeenCalled()

    wrapper.unmount()
  })
})
