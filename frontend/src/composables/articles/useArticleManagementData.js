import {
  computed,
  ref,
} from 'vue'

import {
  getApiErrorMessage,
  articlesApi,
  assessmentsApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

export function useArticleManagementData({
  selectedMembership,
  selectedSkillId,
  route,
  notice,
  courseVersions = ref([]),
  onOpenRouteArticle = async () => {},
}) {
  const articles = ref([])
  const availableAssessments = ref([])
  const articleAssessmentsById = ref(new Map())
  const loading = ref(false)
  const handledRouteArticleKey = ref('')

  const searchQuery = ref('')
  const visibilityFilter = ref('all')
  const assessmentFilter = ref('all')
  const sortMode = ref('ordinal')
  // 'all' | 'none' (статьи без версии курса) | id версии курса строкой
  const versionFilter = ref('all')

  const articlesRequest = createAbortableRequestGuard()

  const visibilityOptions = [
    { value: 'all', label: 'Все статьи' },
    { value: 'visible', label: 'Опубликованные' },
    { value: 'hidden', label: 'Скрытые' },
  ]

  const assessmentFilterOptions = [
    { value: 'all', label: 'Все связи с ассессментами' },
    { value: 'with-assessments', label: 'Есть связанные ассессменты' },
    { value: 'without-assessments', label: 'Без связанных ассессментов' },
  ]

  const sortOptions = [
    { value: 'ordinal', label: 'По порядку' },
    { value: 'title-asc', label: 'Название А–Я' },
    { value: 'title-desc', label: 'Название Я–А' },
  ]

  const versionFilterOptions = computed(() => [
    { value: 'all', label: 'Все версии курса' },
    { value: 'none', label: 'Без версии курса' },
    ...courseVersions.value.map((version) => ({
      value: String(version.id),
      label: version.label,
    })),
  ])

  /** Версия курса, выбранная в фильтре (новая статья создаётся в ней). */
  const filterCourseVersionId = computed(() => {
    const value = versionFilter.value
    return value === 'all' || value === 'none' ? null : Number(value)
  })

  function articleAssessments(articleId) {
    return articleAssessmentsById.value.get(Number(articleId)) ?? []
  }

  const hasActiveFilters = computed(() => {
    return Boolean(searchQuery.value.trim()) ||
      visibilityFilter.value !== 'all' ||
      assessmentFilter.value !== 'all' ||
      versionFilter.value !== 'all' ||
      sortMode.value !== 'ordinal'
  })

  const filteredArticles = computed(() => {
    const query = searchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')

    const result = articles.value.filter((article) => {
      if (
        visibilityFilter.value === 'visible' &&
        !article.publicVisible
      ) {
        return false
      }

      if (
        visibilityFilter.value === 'hidden' &&
        article.publicVisible
      ) {
        return false
      }

      if (versionFilter.value === 'none' && article.courseVersionId) {
        return false
      }

      if (
        filterCourseVersionId.value &&
        Number(article.courseVersionId) !== filterCourseVersionId.value
      ) {
        return false
      }

      const linkedAssessments = articleAssessments(article.id)

      if (
        assessmentFilter.value === 'with-assessments' &&
        !linkedAssessments.length
      ) {
        return false
      }

      if (
        assessmentFilter.value === 'without-assessments' &&
        linkedAssessments.length
      ) {
        return false
      }

      if (!query) {
        return true
      }

      const haystack = [
        article.id,
        article.ordinal,
        article.title,
        article.description,
        ...linkedAssessments.map((assessment) => assessment.title),
      ]
        .filter((value) => value !== null && value !== undefined)
        .join(' ')
        .toLocaleLowerCase('ru-RU')

      return haystack.includes(query)
    })

    return [...result].sort((left, right) => {
      if (sortMode.value === 'title-asc') {
        return String(left.title ?? '').localeCompare(
          String(right.title ?? ''),
          'ru'
        )
      }

      if (sortMode.value === 'title-desc') {
        return String(right.title ?? '').localeCompare(
          String(left.title ?? ''),
          'ru'
        )
      }

      return (
        Number(left.ordinal ?? 0) - Number(right.ordinal ?? 0) ||
        String(left.title ?? '').localeCompare(
          String(right.title ?? ''),
          'ru'
        )
      )
    })
  })

  const filterResultText = computed(() => {
    if (!selectedMembership.value) {
      return 'Сначала выберите навык наставника.'
    }

    return `Показано: ${filteredArticles.value.length} из ${articles.value.length}`
  })

  function articleAssessmentSummary(articleId) {
    const assessments = articleAssessments(articleId)

    if (!assessments.length) {
      return 'Нет связанных ассессментов'
    }

    return assessments
      .map((assessment) => assessment.title || 'Ассессмент без названия')
      .join(', ')
  }

  function resetFilters() {
    searchQuery.value = ''
    visibilityFilter.value = 'all'
    assessmentFilter.value = 'all'
    versionFilter.value = 'all'
    sortMode.value = 'ordinal'
  }

  async function loadArticles({ openRouteArticle = false } = {}) {
    const { requestId, signal } = articlesRequest.begin()

    const membershipId = Number(selectedMembership.value?.id ?? 0)
    const skillId = Number(selectedSkillId.value ?? 0)

    articles.value = []
    availableAssessments.value = []
    articleAssessmentsById.value = new Map()

    if (!membershipId) {
      loading.value = false
      return
    }

    loading.value = true

    try {
      const articlesResponse = await articlesApi.getAll(
        { skillMembershipId: membershipId },
        { signal }
      )

      const nextArticles = listFromResponse(articlesResponse)
        .sort(
          (left, right) =>
            Number(left.ordinal ?? 0) - Number(right.ordinal ?? 0) ||
            String(left.title ?? '').localeCompare(
              String(right.title ?? ''),
              'ru'
            )
        )

      const [assessmentsResponse, assessmentLists] = await Promise.all([
        assessmentsApi.getAll({ skillId }, { signal }),
        Promise.all(
          nextArticles.map((article) =>
            articlesApi.getAssessments(article.id, { signal })
          )
        ),
      ])

      if (!articlesRequest.isCurrent(requestId)) {
        return
      }

      articles.value = nextArticles
      availableAssessments.value = listFromResponse(assessmentsResponse)
        .sort((left, right) =>
          String(left.title ?? '').localeCompare(
            String(right.title ?? ''),
            'ru'
          )
        )

      articleAssessmentsById.value = new Map(
        nextArticles.map((article, index) => [
          Number(article.id),
          listFromResponse(assessmentLists[index]),
        ])
      )

      if (openRouteArticle && route.query.articleId) {
        const routeArticleKey = `${membershipId}:${route.query.articleId}`

        if (handledRouteArticleKey.value !== routeArticleKey) {
          handledRouteArticleKey.value = routeArticleKey

          const article = nextArticles.find(
            (item) => String(item.id) === String(route.query.articleId)
          )

          if (article) {
            await onOpenRouteArticle(article)
          } else {
            notice.value = {
              type: 'info',
              message: 'Статья из ссылки не найдена в выбранном назначении наставника.',
            }
          }
        }
      }
    } catch (error) {
      if (!articlesRequest.isCurrent(requestId)) {
        return
      }

      notice.value = {
        type: 'danger',
        message: getApiErrorMessage(
          error,
          'Не удалось загрузить статьи'
        ),
      }
    } finally {
      if (articlesRequest.isCurrent(requestId)) {
        loading.value = false
      }
    }
  }

  function resetRouteArticleHandling() {
    handledRouteArticleKey.value = ''
  }

  function dispose() {
    articlesRequest.invalidate()
  }

  return {
    articles,
    availableAssessments,
    articleAssessmentsById,
    loading,
    searchQuery,
    visibilityFilter,
    assessmentFilter,
    versionFilter,
    versionFilterOptions,
    filterCourseVersionId,
    sortMode,
    visibilityOptions,
    assessmentFilterOptions,
    sortOptions,
    hasActiveFilters,
    filteredArticles,
    filterResultText,
    articleAssessments,
    articleAssessmentSummary,
    resetFilters,
    loadArticles,
    resetRouteArticleHandling,
    dispose,
  }
}
