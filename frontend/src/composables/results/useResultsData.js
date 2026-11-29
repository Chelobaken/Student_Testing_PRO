import { ref, unref } from 'vue'

import {
  getApiErrorMessage,
  resultsApi,
} from '@/api'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

import {
  sanitizeEmployeeResultData,
} from '@/utils/resultContracts'

/**
 * Owns ResultsView result reads only. Filter-option reads stay in ResultsView,
 * because they form a separate cascade with their own AbortController guard.
 */
export function useResultsData({
  mentorMode,
  skillId,
  assessmentId,
  mentorParams,
  employeeParams,
  setEmployeeAssessmentOptions,
  selectedEmployeeAssessmentIsValid,
  resetInvalidEmployeeAssessment,
  error,
}) {
  const loadingResults = ref(false)
  const resultData = ref(null)
  const resultsRequest = createAbortableRequestGuard()

  function clearResultState() {
    resultData.value = null
    error.value = ''
  }

  function invalidateResults() {
    resultsRequest.invalidate()
    loadingResults.value = false
    resultData.value = null
  }

  function applyEmployeeResultData(data) {
    resultData.value = sanitizeEmployeeResultData(data)
  }

  async function loadEmployeeContextResults() {
    const { requestId, signal } = resultsRequest.begin()

    loadingResults.value = true
    clearResultState()

    const currentSkillId = skillId.value

    try {
      const params = currentSkillId
        ? { skillId: currentSkillId }
        : {}

      const response = await resultsApi.getEmployeeData(params, { signal })

      if (!resultsRequest.isCurrent(requestId)) {
        return
      }

      applyEmployeeResultData(response.data)
      setEmployeeAssessmentOptions(resultData.value)
    } catch (requestError) {
      if (!resultsRequest.isCurrent(requestId)) {
        return
      }

      resultData.value = null
      setEmployeeAssessmentOptions(null)
      error.value = getApiErrorMessage(
        requestError,
        'Не удалось загрузить результаты тестирования.'
      )
    } finally {
      if (resultsRequest.isCurrent(requestId)) {
        loadingResults.value = false
      }
    }
  }

  async function loadResults() {
    const { requestId, signal } = resultsRequest.begin()

    loadingResults.value = true
    clearResultState()

    const useMentorMode = Boolean(unref(mentorMode))
    const params = useMentorMode
      ? mentorParams()
      : employeeParams()

    try {
      if (
        !useMentorMode &&
        assessmentId.value &&
        !selectedEmployeeAssessmentIsValid()
      ) {
        throw new Error(
          'Выбранный assessmentId отсутствует в текущем списке результатов сотрудника.'
        )
      }

      const response = useMentorMode
        ? await resultsApi.getMentorData(params, { signal })
        : await resultsApi.getEmployeeData(params, { signal })

      if (!resultsRequest.isCurrent(requestId)) {
        return
      }

      if (useMentorMode) {
        resultData.value = response.data ?? {
          stats: {
            total: 0,
            right: 0,
            percent: 0,
          },
          attempts: [],
        }
      } else {
        applyEmployeeResultData(response.data)
      }
    } catch (requestError) {
      if (!resultsRequest.isCurrent(requestId)) {
        return
      }

      resultData.value = null
      error.value = getApiErrorMessage(
        requestError,
        'Не удалось загрузить результаты тестирования.'
      )
    } finally {
      if (resultsRequest.isCurrent(requestId)) {
        loadingResults.value = false
      }
    }
  }

  async function onEmployeeAssessmentChange() {
    error.value = ''

    if (!assessmentId.value) {
      await loadEmployeeContextResults()
      return
    }

    /*
     * Backend gives assessmentId priority when skillId + assessmentId are sent.
     * Only ids derived from this employee's current result context are allowed.
     */
    if (!selectedEmployeeAssessmentIsValid()) {
      invalidateResults()
      error.value =
        'Выбранный ассессмент не относится к текущему списку ваших результатов.'
      resetInvalidEmployeeAssessment()
      return
    }

    await loadResults()
  }

  function disposeResultsData() {
    resultsRequest.invalidate()
  }

  return {
    loadingResults,
    resultData,
    invalidateResults,
    loadEmployeeContextResults,
    loadResults,
    onEmployeeAssessmentChange,
    disposeResultsData,
  }
}
