import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'
import { ref } from 'vue'

const {
  getArticles,
  getArticleAssessments,
  getAssessments,
  getApiErrorMessage,
} = vi.hoisted(() => ({
  getArticles: vi.fn(),
  getArticleAssessments: vi.fn(),
  getAssessments: vi.fn(),
  getApiErrorMessage: vi.fn((error, fallback) => error?.message || fallback),
}))

vi.mock('@/api', () => ({
  articlesApi: {
    getAll: getArticles,
    getAssessments: getArticleAssessments,
  },
  assessmentsApi: {
    getAll: getAssessments,
  },
  getApiErrorMessage,
}))

import { useArticleManagementData } from '@/composables/articles/useArticleManagementData'

beforeEach(() => {
  getArticles.mockReset()
  getArticleAssessments.mockReset()
  getAssessments.mockReset()
  getApiErrorMessage.mockClear()
})

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
}

function response(data) {
  return { data }
}

function createHarness({ articleId = null } = {}) {
  const selectedMembership = ref({ id: 10 })
  const selectedSkillId = ref(20)
  const notice = ref({ type: 'info', message: '' })
  const onOpenRouteArticle = vi.fn(async () => undefined)

  const state = useArticleManagementData({
    selectedMembership,
    selectedSkillId,
    route: { query: articleId ? { articleId } : {} },
    notice,
    onOpenRouteArticle,
  })

  return {
    ...state,
    selectedMembership,
    selectedSkillId,
    notice,
    onOpenRouteArticle,
  }
}

describe('article management data', () => {
  it('loads articles, assessments and per-article links for the selected membership', async () => {
    getArticles.mockResolvedValueOnce(response([
      { id: 2, ordinal: 2, title: 'Бета', publicVisible: false },
      { id: 1, ordinal: 1, title: 'Альфа', publicVisible: true },
    ]))
    getAssessments.mockResolvedValueOnce(response([
      { id: 8, title: 'Ассессмент Б' },
      { id: 7, title: 'Ассессмент А' },
    ]))
    getArticleAssessments
      .mockResolvedValueOnce(response([{ id: 7, title: 'Ассессмент А' }]))
      .mockResolvedValueOnce(response([]))

    const state = createHarness()
    await state.loadArticles()

    expect(getArticles).toHaveBeenCalledWith(
      { skillMembershipId: 10 },
      expect.objectContaining({ signal: expect.any(AbortSignal) })
    )
    expect(getAssessments).toHaveBeenCalledWith(
      { skillId: 20 },
      expect.objectContaining({ signal: expect.any(AbortSignal) })
    )
    expect(state.articles.value.map((item) => item.id)).toEqual([1, 2])
    expect(state.availableAssessments.value.map((item) => item.id)).toEqual([7, 8])
    expect(state.articleAssessments(1).map((item) => item.id)).toEqual([7])
    expect(state.articleAssessmentSummary(2)).toBe('Нет связанных ассессментов')
  })

  it('opens a deep-linked article only once for the same membership and route id', async () => {
    getArticles.mockResolvedValue(response([
      { id: 5, ordinal: 1, title: 'Статья' },
    ]))
    getAssessments.mockResolvedValue(response([]))
    getArticleAssessments.mockResolvedValue(response([]))

    const state = createHarness({ articleId: '5' })

    await state.loadArticles({ openRouteArticle: true })
    await state.loadArticles({ openRouteArticle: true })

    expect(state.onOpenRouteArticle).toHaveBeenCalledTimes(1)
    expect(state.onOpenRouteArticle).toHaveBeenCalledWith(
      expect.objectContaining({ id: 5 })
    )

    state.resetRouteArticleHandling()
    await state.loadArticles({ openRouteArticle: true })
    expect(state.onOpenRouteArticle).toHaveBeenCalledTimes(2)
  })

  it('ignores stale responses after the membership context changes', async () => {
    const firstArticles = deferred()

    getArticles
      .mockReturnValueOnce(firstArticles.promise)
      .mockResolvedValueOnce(response([
        { id: 22, ordinal: 1, title: 'Новая статья' },
      ]))
    getAssessments.mockResolvedValue(response([]))
    getArticleAssessments.mockResolvedValue(response([]))

    const state = createHarness()
    const firstLoad = state.loadArticles()

    state.selectedMembership.value = { id: 11 }
    state.selectedSkillId.value = 21
    const secondLoad = state.loadArticles()

    firstArticles.resolve(response([
      { id: 10, ordinal: 1, title: 'Старая статья' },
    ]))

    await Promise.all([firstLoad, secondLoad])

    expect(state.articles.value.map((item) => item.id)).toEqual([22])
  })


  it('aborts the superseded article cascade and keeps the current loading state isolated', async () => {
    const first = deferred()
    const configs = []

    getArticles
      .mockImplementationOnce((_params, config) => {
        configs.push(config)
        return first.promise
      })
      .mockImplementationOnce((_params, config) => {
        configs.push(config)
        return Promise.resolve(response([
          { id: 22, ordinal: 1, title: 'Новая статья' },
        ]))
      })
    getAssessments.mockResolvedValue(response([]))
    getArticleAssessments.mockResolvedValue(response([]))

    const state = createHarness()
    const firstLoad = state.loadArticles()

    state.selectedMembership.value = { id: 11 }
    state.selectedSkillId.value = 21
    const secondLoad = state.loadArticles()

    expect(configs[0].signal.aborted).toBe(true)
    expect(configs[1].signal.aborted).toBe(false)

    await secondLoad
    expect(state.loading.value).toBe(false)
    expect(state.articles.value.map((item) => item.id)).toEqual([22])

    first.resolve(response([
      { id: 10, ordinal: 1, title: 'Старая статья' },
    ]))
    await firstLoad

    expect(state.articles.value.map((item) => item.id)).toEqual([22])
    expect(state.notice.value.message).toBe('')
  })

  it('filters by visibility, linked assessments and search text', async () => {
    getArticles.mockResolvedValueOnce(response([
      { id: 1, ordinal: 2, title: 'Закрытая', description: '', publicVisible: false },
      { id: 2, ordinal: 1, title: 'Открытая', description: 'Основы', publicVisible: true },
    ]))
    getAssessments.mockResolvedValueOnce(response([{ id: 4, title: 'Контрольный' }]))
    getArticleAssessments.mockImplementation((articleId) => {
      return Promise.resolve(
        response(
          Number(articleId) === 1
            ? [{ id: 4, title: 'Контрольный' }]
            : []
        )
      )
    })

    const state = createHarness()
    await state.loadArticles()

    state.visibilityFilter.value = 'visible'
    expect(state.filteredArticles.value.map((item) => item.id)).toEqual([2])

    state.visibilityFilter.value = 'all'
    state.assessmentFilter.value = 'without-assessments'
    expect(state.filteredArticles.value.map((item) => item.id)).toEqual([2])

    state.assessmentFilter.value = 'all'
    state.searchQuery.value = 'контрольный'
    expect(state.filteredArticles.value.map((item) => item.id)).toEqual([1])
  })
})
