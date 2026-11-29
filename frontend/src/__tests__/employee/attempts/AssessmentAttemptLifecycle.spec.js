import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  useAssessmentAttemptLifecycle,
} from '@/composables/assessments/useAssessmentAttemptLifecycle'

import {
  readCompletedAssessmentSession,
  saveCompletedAssessmentSession,
} from '@/utils/completedAssessmentSession'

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

function startResponse({
  assessmentId = 12,
  assignmentId = 34,
  attemptId = 56,
  title = 'Ассессмент',
} = {}) {
  return {
    data: {
      attemptId,
      assignmentId,
      assessment: {
        id: assessmentId,
        assignmentId,
        title,
        attemptsAllowed: 3,
      },
      questions: [
        {
          id: 701,
          type: 4,
          text: 'Вопрос',
        },
      ],
    },
  }
}

function createHarness({
  api,
  route = {
    assessmentId: 12,
    assignmentId: 34,
  },
} = {}) {
  const context = {
    ...route,
  }

  const resetAnswers = vi.fn()
  const initializeAttemptAnswers = vi.fn()
  const beforeSubmit = vi.fn()
  const clearAttemptDraft = vi.fn()
  const cancelDraftPersistence = vi.fn()
  const scrollToResult = vi.fn()

  const lifecycle = useAssessmentAttemptLifecycle({
    getRouteContext: () => ({ ...context }),
    isSameRouteContext: (candidate) => (
      candidate?.assessmentId === context.assessmentId &&
      candidate?.assignmentId === context.assignmentId
    ),
    resetAnswers,
    initializeAttemptAnswers,
    buildSubmission: () => ({
      questionIds: [701],
      answers: ['Ответ'],
      selectedOptionIds: [[]],
    }),
    beforeSubmit,
    clearAttemptDraft,
    cancelDraftPersistence,
    api,
    resolveApiError: (error, fallback) => (
      error?.message || fallback
    ),
    scrollToResult,
  })

  return {
    context,
    lifecycle,
    resetAnswers,
    initializeAttemptAnswers,
    beforeSubmit,
    clearAttemptDraft,
    cancelDraftPersistence,
    scrollToResult,
  }
}

describe('useAssessmentAttemptLifecycle', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.clearAllMocks()
  })

  it('starts the assignment attempt and initializes answers only for the current route', async () => {
    const api = {
      startAttempt: vi.fn().mockResolvedValue(
        startResponse()
      ),
      submitAttempt: vi.fn(),
    }

    const {
      lifecycle,
      initializeAttemptAnswers,
    } = createHarness({ api })

    await lifecycle.loadAssessment()

    expect(api.startAttempt).toHaveBeenCalledWith(34)
    expect(lifecycle.attemptId.value).toBe(56)
    expect(lifecycle.assessment.value?.id).toBe(12)
    expect(lifecycle.questions.value).toHaveLength(1)
    expect(initializeAttemptAnswers).toHaveBeenCalledWith({
      assessmentId: 12,
      assignmentId: 34,
    })
  })

  it('does not let an older start response overwrite a newer route context', async () => {
    const first = deferred()
    const second = deferred()

    const api = {
      startAttempt: vi.fn()
        .mockImplementationOnce(() => first.promise)
        .mockImplementationOnce(() => second.promise),
      submitAttempt: vi.fn(),
    }

    const {
      context,
      lifecycle,
    } = createHarness({ api })

    const firstLoad = lifecycle.loadAssessment()

    context.assessmentId = 13
    context.assignmentId = 35

    const secondLoad = lifecycle.loadAssessment()

    second.resolve(
      startResponse({
        assessmentId: 13,
        assignmentId: 35,
        attemptId: 200,
        title: 'Новый ассессмент',
      })
    )

    await secondLoad

    first.resolve(
      startResponse({
        assessmentId: 12,
        assignmentId: 34,
        attemptId: 100,
        title: 'Старый ассессмент',
      })
    )

    await firstLoad

    expect(lifecycle.assessment.value?.title).toBe('Новый ассессмент')
    expect(lifecycle.attemptId.value).toBe(200)
  })

  it('rejects a start response from another assignment context', async () => {
    const api = {
      startAttempt: vi.fn().mockResolvedValue(
        startResponse({
          assignmentId: 99,
        })
      ),
      submitAttempt: vi.fn(),
    }

    const { lifecycle } =
      createHarness({ api })

    await lifecycle.loadAssessment()

    expect(lifecycle.attemptId.value).toBeNull()
    expect(lifecycle.error.value).toContain(
      'не соответствует открытому ассессменту'
    )
  })

  it('restores a completed session without starting another attempt', async () => {
    saveCompletedAssessmentSession({
      assessmentId: 12,
      assignmentId: 34,
      attemptId: 56,
      assessment: {
        id: 12,
        title: 'Завершённый ассессмент',
      },
      resultData: {
        correctCount: 1,
        totalCount: 1,
        score: 1,
        details: [],
      },
    })

    const api = {
      startAttempt: vi.fn(),
      submitAttempt: vi.fn(),
    }

    const {
      lifecycle,
      clearAttemptDraft,
    } = createHarness({ api })

    await lifecycle.loadAssessment()

    expect(api.startAttempt).not.toHaveBeenCalled()
    expect(lifecycle.submitted.value).toBe(true)
    expect(lifecycle.attemptId.value).toBe(56)
    expect(clearAttemptDraft).toHaveBeenCalledWith({
      assessmentId: 12,
      assignmentId: 34,
    })
  })

  it('blocks a blind retry when submit outcome is unknown', async () => {
    const api = {
      startAttempt: vi.fn().mockResolvedValue(
        startResponse()
      ),
      submitAttempt: vi.fn().mockRejectedValue({
        code: 'ERR_NETWORK',
        isAxiosError: true,
        config: {
          url: '/submit',
        },
      }),
    }

    const {
      lifecycle,
      beforeSubmit,
    } = createHarness({ api })

    await lifecycle.loadAssessment()
    await lifecycle.submitAssessment()
    await lifecycle.submitAssessment()

    expect(beforeSubmit).toHaveBeenCalledTimes(1)
    expect(api.submitAttempt).toHaveBeenCalledTimes(1)
    expect(lifecycle.submitOutcomeUnknown.value).toBe(true)
    expect(lifecycle.error.value).toContain(
      'повторная отправка заблокирована'
    )
  })

  it('clears draft state and saves the completed marker after a confirmed submit', async () => {
    const api = {
      startAttempt: vi.fn().mockResolvedValue(
        startResponse()
      ),
      submitAttempt: vi.fn().mockResolvedValue({
        data: {
          correctCount: 1,
          totalCount: 1,
          score: 1,
          details: [],
        },
      }),
    }

    const {
      lifecycle,
      beforeSubmit,
      clearAttemptDraft,
      cancelDraftPersistence,
      scrollToResult,
    } = createHarness({ api })

    await lifecycle.loadAssessment()
    await lifecycle.submitAssessment()

    expect(beforeSubmit).toHaveBeenCalledTimes(1)
    expect(clearAttemptDraft).toHaveBeenLastCalledWith({
      assessmentId: 12,
      assignmentId: 34,
      attemptId: 56,
    })
    expect(cancelDraftPersistence).toHaveBeenCalledTimes(1)
    expect(lifecycle.submitted.value).toBe(true)
    expect(scrollToResult).toHaveBeenCalledTimes(1)

    expect(
      readCompletedAssessmentSession(12, 34)?.attemptId
    ).toBe(56)
  })
})
