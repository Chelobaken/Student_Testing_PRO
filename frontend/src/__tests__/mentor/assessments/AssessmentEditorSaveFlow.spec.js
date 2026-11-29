import {
  describe,
  expect,
  it,
  vi,
} from 'vitest'
import { ref } from 'vue'

import {
  useAssessmentEditorSaveFlow,
} from '@/composables/assessments/useAssessmentEditorSaveFlow'
import {
  AssessmentCreationFlowError,
} from '@/utils/createAssessmentWithAssignments'

function fixture(overrides = {}) {
  const form = ref({
    title: '  Итоговый ассессмент  ',
    description: ' Описание ',
    attemptsAllowed: 2,
    questionCount: 5,
    textQuestionCount: 1,
    singleAnswerQuestionCount: 2,
    multipleAnswerQuestionCount: 1,
    matchingQuestionCount: 1,
    status: 2,
    availableFrom: '2026-09-28T10:00',
    availableUntil: '2026-10-28T10:00',
  })
  const selectedTopicId = ref('30')
  const selectedTeamIds = ref([2, 3])
  const teamTargets = ref([
    {
      teamId: 2,
      assignmentIds: [101, 102],
    },
    {
      teamId: 3,
      assignmentIds: [102, 103],
    },
  ])
  const notice = ref({ type: 'info', message: '' })
  const validationError = vi.fn(() => '')
  const ensureSelectedMembershipActive = vi.fn()
    .mockResolvedValue({ id: 10 })
  const markEditorClean = vi.fn()
  const api = {
    create: vi.fn(),
    createAssignments: vi.fn(),
    delete: vi.fn(),
  }
  const createFlow = vi.fn().mockResolvedValue({
    assessment: { id: 77 },
  })

  const flow = useAssessmentEditorSaveFlow({
    form,
    selectedTopicId,
    selectedTeamIds,
    teamTargets,
    validationError,
    ensureSelectedMembershipActive,
    markEditorClean,
    notice,
    api,
    createFlow,
    errorMessage: (_error, fallback) => fallback,
    ...overrides,
  })

  return {
    flow,
    form,
    selectedTopicId,
    selectedTeamIds,
    teamTargets,
    notice,
    validationError,
    ensureSelectedMembershipActive,
    markEditorClean,
    api,
    createFlow,
  }
}

describe('useAssessmentEditorSaveFlow', () => {
  it('revalidates membership and creates one assignment per unique target', async () => {
    const f = fixture()

    await f.flow.createAssessment()

    expect(
      f.ensureSelectedMembershipActive
    ).toHaveBeenCalledTimes(1)

    expect(f.createFlow).toHaveBeenCalledTimes(1)
    const args = f.createFlow.mock.calls[0][0]

    expect(args.assignmentIds).toEqual([
      101,
      102,
      103,
    ])
    expect(args.assessmentPayload).toMatchObject({
      title: 'Итоговый ассессмент',
      description: 'Описание',
      attemptsAllowed: 2,
      questionCount: 5,
    })
    expect(args.assessmentPayload.selectionRules[0]).toMatchObject({
      topicId: 30,
      questionCount: 5,
      textQuestionCount: 1,
      singleAnswerQuestionCount: 2,
      multipleAnswerQuestionCount: 1,
      matchingQuestionCount: 1,
    })

    expect(f.notice.value).toEqual({
      type: 'success',
      message:
        'Ассессмент #77 создан и назначен выбранным командам.',
    })
    expect(f.markEditorClean).toHaveBeenCalledTimes(1)
    expect(f.flow.saving.value).toBe(false)
  })

  it('does not mutate when validation fails', async () => {
    const f = fixture({
      validationError: vi.fn(() => 'Ошибка формы'),
    })

    await f.flow.createAssessment()

    expect(f.createFlow).not.toHaveBeenCalled()
    expect(
      f.ensureSelectedMembershipActive
    ).not.toHaveBeenCalled()
    expect(f.notice.value).toEqual({
      type: 'danger',
      message: 'Ошибка формы',
    })
  })

  it('does not mark editor clean after rolled-back assignment failure', async () => {
    const cause = new Error('assignment failed')
    const f = fixture({
      createFlow: vi.fn().mockRejectedValue(
        new AssessmentCreationFlowError({
          cause,
          assessmentId: 77,
          createdAssignmentCount: 1,
          rollbackSucceeded: true,
        })
      ),
    })

    await f.flow.createAssessment()

    expect(f.markEditorClean).not.toHaveBeenCalled()
    expect(f.notice.value.type).toBe('danger')
    expect(f.notice.value.message).toContain(
      'Создание ассессмента отменено'
    )
  })

  it('surfaces the unfinished assessment id when rollback fails', async () => {
    const cause = new Error('assignment failed')
    const f = fixture({
      createFlow: vi.fn().mockRejectedValue(
        new AssessmentCreationFlowError({
          cause,
          assessmentId: 88,
          createdAssignmentCount: 0,
          rollbackSucceeded: false,
          rollbackError: new Error('delete failed'),
        })
      ),
    })

    await f.flow.createAssessment()

    expect(f.markEditorClean).not.toHaveBeenCalled()
    expect(f.notice.value.message).toContain('ассессмент #88')
    expect(f.notice.value.message).toContain(
      'Не создавайте ассессмент повторно'
    )
  })

  it('assigns the assessment to a course version once (scope 2) instead of team workloads', async () => {
    const {
      flow,
      createFlow,
      notice,
    } = fixture({
      assignmentTarget: ref('version'),
      selectedCourseVersionId: ref('9'),
      courseVersionLabel: () => 'Java · v2',
    })

    await flow.createAssessment()

    const options = createFlow.mock.calls[0][0]
    expect(options.assignmentIds).toEqual([9])
    expect(options.assignmentPayload(9)).toMatchObject({
      scope: 2,
      courseVersionId: 9,
      courseArticleId: null,
      mentoringAssignmentId: null,
      status: 2,
    })
    expect(notice.value.message).toContain('назначен версии курса «Java · v2»')
  })
})
