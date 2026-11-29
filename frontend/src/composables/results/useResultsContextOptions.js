import {
  onBeforeUnmount,
  ref,
} from 'vue'

import {
  getApiErrorMessage,
  articlesApi,
  resultsApi,
  skillsApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

export function useResultsContextOptions({
  authStore,
  mentorMode,
  skills,
  articles,
  assessments,
  teams,
  employees,
  skillId,
  articleId,
  assessmentId,
  teamId,
  resetAfterSkill,
  resetAfterArticle,
  resetAfterAssessment,
  resetAfterTeam,
  resetEmployeeSkill,
  invalidateResults,
  loadEmployeeContextResults,
  disposeResultsData,
  error,
}) {
  const loadingInitial = ref(false)
  const loadingOptions = ref(false)

  // These option reads belong to this view only. Shared context requests must
  // not be aborted when one of their consumers leaves a page.
  const initialRequest = createAbortableRequestGuard()
  const optionsRequest = createAbortableRequestGuard()

  async function loadMentorSkills(signal) {
    const response = authStore.isAdminMode
      ? await skillsApi.getAll({ signal })
      : await resultsApi.getMentorSkills({ signal })

    return listFromResponse(response)
  }

  async function loadEmployeeSkills(signal) {
    const response = await resultsApi.getEmployeeSkills({ signal })
    return listFromResponse(response)
  }

  async function onSkillChange() {
    invalidateResults()
    error.value = ''

    if (!mentorMode.value) {
      optionsRequest.invalidate()
      loadingOptions.value = false
      resetEmployeeSkill()
      await loadEmployeeContextResults()
      return
    }

    const { requestId, signal } = optionsRequest.begin()
    resetAfterSkill()

    const currentSkillId = skillId.value
    if (!currentSkillId) {
      loadingOptions.value = false
      return
    }

    loadingOptions.value = true

    try {
      const response = authStore.isAdminMode
        ? await articlesApi.getAll({ skillId: currentSkillId }, { signal })
        : await resultsApi.getMentorArticles(currentSkillId, { signal })

      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      articles.value = listFromResponse(response)
    } catch (requestError) {
      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      error.value = getApiErrorMessage(
        requestError,
        'Не удалось загрузить статьи.'
      )
    } finally {
      if (optionsRequest.isCurrent(requestId)) {
        loadingOptions.value = false
      }
    }
  }

  async function onArticleChange() {
    invalidateResults()
    const { requestId, signal } = optionsRequest.begin()
    resetAfterArticle()
    error.value = ''

    const currentArticleId = articleId.value
    if (!currentArticleId) {
      loadingOptions.value = false
      return
    }

    loadingOptions.value = true

    try {
      const response = authStore.isAdminMode
        ? await articlesApi.getAssessments(currentArticleId, { signal })
        : await resultsApi.getMentorAssessments(currentArticleId, { signal })

      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      assessments.value = listFromResponse(response)
    } catch (requestError) {
      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      error.value = getApiErrorMessage(
        requestError,
        'Не удалось загрузить ассессменты.'
      )
    } finally {
      if (optionsRequest.isCurrent(requestId)) {
        loadingOptions.value = false
      }
    }
  }

  async function onAssessmentChange() {
    invalidateResults()
    const { requestId, signal } = optionsRequest.begin()
    resetAfterAssessment()
    error.value = ''

    const currentAssessmentId = assessmentId.value
    if (!currentAssessmentId) {
      loadingOptions.value = false
      return
    }

    loadingOptions.value = true

    try {
      const response = await resultsApi.getMentorTeams(currentAssessmentId, { signal })

      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      teams.value = listFromResponse(response)
    } catch (requestError) {
      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      error.value = getApiErrorMessage(
        requestError,
        'Не удалось загрузить команды.'
      )
    } finally {
      if (optionsRequest.isCurrent(requestId)) {
        loadingOptions.value = false
      }
    }
  }

  async function onTeamChange() {
    invalidateResults()
    const { requestId, signal } = optionsRequest.begin()
    resetAfterTeam()
    error.value = ''

    const currentTeamId = teamId.value
    if (!currentTeamId) {
      loadingOptions.value = false
      return
    }

    loadingOptions.value = true

    try {
      const response = await resultsApi.getMentorEmployees(currentTeamId, { signal })

      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      employees.value = listFromResponse(response)
    } catch (requestError) {
      if (!optionsRequest.isCurrent(requestId)) {
        return
      }

      error.value = getApiErrorMessage(
        requestError,
        'Не удалось загрузить сотрудников.'
      )
    } finally {
      if (optionsRequest.isCurrent(requestId)) {
        loadingOptions.value = false
      }
    }
  }

  async function init() {
    const { requestId, signal } = initialRequest.begin()
    optionsRequest.invalidate()
    invalidateResults()
    loadingOptions.value = false
    loadingInitial.value = true
    error.value = ''

    try {
      if (mentorMode.value) {
        const freshSkills = await loadMentorSkills(signal)
        if (initialRequest.isCurrent(requestId)) {
          skills.value = freshSkills
        }
      } else {
        const freshSkills = await loadEmployeeSkills(signal)
        if (initialRequest.isCurrent(requestId)) {
          skills.value = freshSkills
          await loadEmployeeContextResults()
        }
      }
    } catch (requestError) {
      if (initialRequest.isCurrent(requestId)) {
        error.value = getApiErrorMessage(
          requestError,
          'Не удалось инициализировать страницу результатов.'
        )
      }
    } finally {
      if (initialRequest.isCurrent(requestId)) {
        loadingInitial.value = false
      }
    }
  }

  function dispose() {
    initialRequest.invalidate()
    optionsRequest.invalidate()
    disposeResultsData()
  }

  onBeforeUnmount(dispose)

  return {
    loadingInitial,
    loadingOptions,
    init,
    onSkillChange,
    onArticleChange,
    onAssessmentChange,
    onTeamChange,
    dispose,
  }
}
