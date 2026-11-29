import { ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('@/api', () => ({
  getApiErrorMessage: (_error, fallback) => fallback,
  resultsApi: {
    getEmployeeData: vi.fn(),
    getMentorData: vi.fn(),
  },
}))

import { resultsApi } from '@/api'
import { useResultsData } from '@/composables/results/useResultsData'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((done, fail) => {
    resolve = done
    reject = fail
  })
  return { promise, resolve, reject }
}

function setup({ mentor = false } = {}) {
  const mentorMode = ref(mentor)
  const skillId = ref('')
  const assessmentId = ref('')
  const assessments = ref([])
  const error = ref('')

  const api = useResultsData({
    mentorMode,
    skillId,
    assessmentId,
    mentorParams: () => ({ assessmentId: assessmentId.value || undefined }),
    employeeParams: () => ({ skillId: skillId.value || undefined, assessmentId: assessmentId.value || undefined }),
    setEmployeeAssessmentOptions: (data) => {
      const attempts = Array.isArray(data?.attempts) ? data.attempts : []
      assessments.value = attempts.map((attempt) => ({ id: attempt.assessmentId }))
    },
    selectedEmployeeAssessmentIsValid: () => !assessmentId.value || assessments.value.some((item) => String(item.id) === String(assessmentId.value)),
    resetInvalidEmployeeAssessment: () => { assessmentId.value = '' },
    error,
  })

  return { ...api, mentorMode, skillId, assessmentId, assessments, error }
}

describe('useResultsData', () => {
  beforeEach(() => vi.clearAllMocks())

  it('loads and sanitizes employee context while deriving allowed assessment ids', async () => {
    resultsApi.getEmployeeData.mockResolvedValue({
      data: { attempts: [{ attemptId: 1, assessmentId: 31, assessmentName: 'A', isCorrect: true }] },
    })
    const data = setup()
    data.skillId.value = 17
    await data.loadEmployeeContextResults()

    expect(resultsApi.getEmployeeData).toHaveBeenCalledWith({ skillId: 17 }, expect.objectContaining({ signal: expect.any(AbortSignal) }))
    expect(data.assessments.value).toEqual([{ id: 31 }])
    expect(data.resultData.value.attempts[0]).not.toHaveProperty('isCorrect')
    expect(data.loadingResults.value).toBe(false)
  })

  it('loads mentor results with mentor params', async () => {
    resultsApi.getMentorData.mockResolvedValue({ data: { attempts: [{ attemptId: 2 }] } })
    const data = setup({ mentor: true })
    data.assessmentId.value = 44
    await data.loadResults()
    expect(resultsApi.getMentorData).toHaveBeenCalledWith({ assessmentId: 44 }, expect.objectContaining({ signal: expect.any(AbortSignal) }))
    expect(data.resultData.value.attempts).toEqual([{ attemptId: 2 }])
  })

  it('cancels an older results read and ignores its late response', async () => {
    const first = deferred()
    resultsApi.getMentorData
      .mockImplementationOnce((_params, { signal }) => {
        expect(signal).toBeInstanceOf(AbortSignal)
        return first.promise
      })
      .mockResolvedValueOnce({ data: { attempts: [{ attemptId: 2 }] } })

    const data = setup({ mentor: true })
    const oldRequest = data.loadResults()
    await Promise.resolve()
    const newRequest = data.loadResults()
    await newRequest
    first.resolve({ data: { attempts: [{ attemptId: 1 }] } })
    await oldRequest

    expect(data.resultData.value.attempts).toEqual([{ attemptId: 2 }])
  })

  it('rejects a employee assessment outside the current result context without another request', async () => {
    const data = setup()
    data.assessments.value = [{ id: 31 }]
    data.assessmentId.value = 999
    await data.onEmployeeAssessmentChange()

    expect(resultsApi.getEmployeeData).not.toHaveBeenCalled()
    expect(data.assessmentId.value).toBe('')
    expect(data.resultData.value).toBeNull()
    expect(data.error.value).toContain('не относится')
  })
})
