import {
  nextTick,
  ref,
} from 'vue'

import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

const {
  getAll,
  getOne,
} = vi.hoisted(() => ({
  getAll: vi.fn(),
  getOne: vi.fn(),
}))

vi.mock('@/api', () => ({
  getApiErrorMessage: (error, fallback) =>
    error?.message || fallback,
  topicsApi: {
    getAll,
    getOne,
  },
}))

import {
  useMentorTopicsData,
} from '@/composables/mentor/useMentorTopicsData'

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

function createState({
  routeQuery = {},
} = {}) {
  const selectedMembership = ref({
    id: 10,
    skillId: 20,
  })
  const selectedSkillId = ref(20)
  const selectedSkill = ref({
    id: 20,
    name: 'Алгоритмы',
  })
  const onOpenRouteTopic = vi.fn()

  const data = useMentorTopicsData({
    route: {
      query: routeQuery,
    },
    selectedMembership,
    selectedSkillId,
    selectedSkill,
    onOpenRouteTopic,
  })

  return {
    ...data,
    selectedMembership,
    selectedSkillId,
    selectedSkill,
    onOpenRouteTopic,
  }
}

describe('useMentorTopicsData', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('loads topics for the selected membership and keeps filtering local', async () => {
    getAll.mockResolvedValue({
      data: [
        {
          id: 2,
          ordinal: 2,
          name: 'Графы',
          description: null,
        },
        {
          id: 1,
          ordinal: 1,
          name: 'Сортировки',
          description: 'Базовые алгоритмы',
        },
      ],
    })

    const state = createState()

    await state.loadTopics()

    expect(getAll).toHaveBeenCalledWith(
      { skillMembershipId: 10 },
      expect.objectContaining({ signal: expect.any(AbortSignal) })
    )
    expect(state.topics.value.map((topic) => topic.id))
      .toEqual([1, 2])
    expect(state.contextHint.value)
      .toContain('Алгоритмы')

    state.descriptionFilter.value = 'with-description'
    state.searchQuery.value = 'сорт'
    await nextTick()

    expect(state.filteredTopics.value.map((topic) => topic.id))
      .toEqual([1])
    expect(getAll).toHaveBeenCalledTimes(1)
  })

  it('opens a route topic only after it is verified against the membership', async () => {
    getAll.mockResolvedValue({
      data: [],
    })
    getOne.mockResolvedValue({
      data: {
        id: 7,
        ordinal: 3,
        name: 'Деревья',
        skillMembershipId: 10,
      },
    })

    const state = createState({
      routeQuery: {
        topicId: '7',
      },
    })

    await state.loadTopics({
      openRouteTopic: true,
    })

    expect(getOne).toHaveBeenCalledWith(
      '7',
      expect.objectContaining({ signal: expect.any(AbortSignal) })
    )
    expect(state.onOpenRouteTopic).toHaveBeenCalledTimes(1)
    expect(state.onOpenRouteTopic).toHaveBeenCalledWith(
      expect.objectContaining({
        id: 7,
        skillMembershipId: 10,
      })
    )
  })

  it('ignores stale topic responses after the membership context changes', async () => {
    const first = deferred()
    const second = deferred()

    getAll
      .mockReturnValueOnce(first.promise)
      .mockReturnValueOnce(second.promise)

    const state = createState()

    const firstLoad = state.loadTopics()

    state.selectedMembership.value = {
      id: 11,
      skillId: 21,
    }
    state.selectedSkillId.value = 21

    const secondLoad = state.loadTopics()

    second.resolve({
      data: [
        {
          id: 11,
          ordinal: 1,
          name: 'Новый контекст',
        },
      ],
    })
    await secondLoad

    first.resolve({
      data: [
        {
          id: 10,
          ordinal: 1,
          name: 'Старый контекст',
        },
      ],
    })
    await firstLoad

    expect(state.topics.value).toEqual([
      expect.objectContaining({
        id: 11,
        name: 'Новый контекст',
      }),
    ])
  })


  it('does not let a stale route-topic lookup consume the current deep link', async () => {
    const firstTopic = deferred()
    const firstSignals = []

    getAll.mockImplementation((_params, config) => {
      firstSignals.push(config.signal)
      return Promise.resolve({ data: [] })
    })
    getOne
      .mockReturnValueOnce(firstTopic.promise)
      .mockResolvedValueOnce({
        data: {
          id: 7,
          ordinal: 3,
          name: 'Деревья',
          skillMembershipId: 10,
        },
      })

    const state = createState({
      routeQuery: { topicId: '7' },
    })

    const firstLoad = state.loadTopics({ openRouteTopic: true })

    await vi.waitFor(() => {
      expect(getOne).toHaveBeenCalledTimes(1)
    })

    const secondLoad = state.loadTopics({ openRouteTopic: true })

    await secondLoad

    firstTopic.resolve({
      data: {
        id: 7,
        ordinal: 3,
        name: 'Старый ответ',
        skillMembershipId: 10,
      },
    })
    await firstLoad

    expect(firstSignals[0].aborted).toBe(true)
    expect(state.onOpenRouteTopic).toHaveBeenCalledTimes(1)
    expect(state.onOpenRouteTopic).toHaveBeenCalledWith(
      expect.objectContaining({
        id: 7,
        name: 'Деревья',
      })
    )
  })

  it('clears topics when there is no selected membership', async () => {
    const state = createState()
    state.topics.value = [
      {
        id: 1,
        ordinal: 1,
        name: 'Старая тема',
      },
    ]
    state.selectedMembership.value = null

    await state.loadTopics()

    expect(state.topics.value).toEqual([])
    expect(getAll).not.toHaveBeenCalled()
    expect(state.filterResultText.value)
      .toBe('Сначала выберите навык наставника.')
  })
})
