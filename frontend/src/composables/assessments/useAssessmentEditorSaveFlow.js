import {
  ref,
} from 'vue'

const SCOPE_COURSE_VERSION = 2
const SCOPE_MENTORING_ASSIGNMENT = 4

import {
  getApiErrorMessage,
  assessmentsApi,
} from '@/api'

import {
  createAssessmentWithAssignments,
  AssessmentCreationFlowError,
} from '@/utils/createAssessmentWithAssignments'

export function useAssessmentEditorSaveFlow({
  form,
  selectedTopicId,
  selectedTeamIds,
  teamTargets,
  assignmentTarget = ref('teams'),
  selectedCourseVersionId = ref(''),
  courseVersionLabel = () => '',
  validationError,
  ensureSelectedMembershipActive,
  markEditorClean,
  notice,
  api = assessmentsApi,
  createFlow = createAssessmentWithAssignments,
  errorMessage = getApiErrorMessage,
}) {
  const saving = ref(false)

  async function createAssessment() {
    const validationMessage =
      validationError()

    if (validationMessage) {
      notice.value = {
        type: 'danger',
        message: validationMessage,
      }
      return
    }

    const toCourseVersion = assignmentTarget.value === 'version'

    // Для версии курса — одно назначение на версию; ассессмент получат все команды,
    // которым версия выдана в нагрузке наставников (в том числе выданные позже).
    const assignmentIds = toCourseVersion
      ? [Number(selectedCourseVersionId.value)].filter(Boolean)
      : [
      ...new Set(
        teamTargets.value
          .filter(
            (target) =>
              selectedTeamIds.value.some(
                (id) =>
                  Number(id) ===
                  Number(target.teamId)
              )
          )
          .flatMap(
            (target) =>
              target.assignmentIds
          )
      ),
    ]

    if (!assignmentIds.length) {
      notice.value = {
        type: 'danger',
        message: toCourseVersion
          ? 'Выберите версию курса.'
          : 'Не удалось определить учебные назначения для выбранных команд.',
      }
      return
    }

    saving.value = true

    const availableFromUtc =
      new Date(
        form.value.availableFrom
      ).toISOString()

    const availableUntilUtc =
      new Date(
        form.value.availableUntil
      ).toISOString()

    const assessmentPayload = {
      title: form.value.title.trim(),
      description:
        form.value.description.trim() ||
        null,
      duration: null,
      attemptsAllowed:
        Number(
          form.value.attemptsAllowed
        ) || 1,
      showAiFeedback:
        form.value.showAiFeedback !== false,
      questionCount:
        Number(
          form.value.questionCount
        ),
      selectionRules: [
        {
          courseArticleId: null,
          topicId:
            Number(
              selectedTopicId.value
            ),
          questionCount:
            Number(
              form.value.questionCount
            ),
          textQuestionCount:
            Number(
              form.value
                .textQuestionCount
            ),
          singleAnswerQuestionCount:
            Number(
              form.value
                .singleAnswerQuestionCount
            ),
          multipleAnswerQuestionCount:
            Number(
              form.value
                .multipleAnswerQuestionCount
            ),
          matchingQuestionCount:
            Number(
              form.value
                .matchingQuestionCount
            ),
          ordinal: 1,
        },
      ],
    }

    try {
      await ensureSelectedMembershipActive()

      const { assessment } =
        await createFlow({
          createAssessment: (payload) =>
            api.create(payload),
          createAssignment: (
            assessmentId,
            payload
          ) =>
            api.createAssignments(
              assessmentId,
              payload
            ),
          deleteAssessment: (assessmentId) =>
            api.delete(assessmentId),
          assessmentPayload,
          assignmentIds,
          assignmentPayload: (
            assignmentId
          ) => (toCourseVersion
            ? {
              scope: SCOPE_COURSE_VERSION,
              courseVersionId: Number(assignmentId),
              courseArticleId: null,
              mentoringAssignmentId: null,
              availableFromUtc,
              availableUntilUtc,
              status: Number(form.value.status),
            }
            : {
              scope: SCOPE_MENTORING_ASSIGNMENT,
              courseVersionId: null,
              courseArticleId: null,
              mentoringAssignmentId:
                Number(assignmentId),
              availableFromUtc,
              availableUntilUtc,
              status:
                Number(form.value.status),
            }),
        })

      notice.value = {
        type: 'success',
        message: toCourseVersion
          ? `Ассессмент #${assessment.id} создан и назначен версии курса «${courseVersionLabel(selectedCourseVersionId.value)}»: его получат все команды, которым выдана эта версия.`
          : `Ассессмент #${assessment.id} создан и назначен выбранным командам.`,
      }

      markEditorClean()
    } catch (error) {
      if (
        error instanceof
        AssessmentCreationFlowError
      ) {
        const assignmentMessage =
          errorMessage(
            error.cause,
            'Не удалось создать назначение ассессмента'
          )

        if (error.rollbackSucceeded) {
          notice.value = {
            type: 'danger',
            message:
              `${assignmentMessage}. Создание ассессмента отменено, частичные назначения удалены.`,
          }
        } else {
          notice.value = {
            type: 'danger',
            message:
              `${assignmentMessage}. Не удалось автоматически удалить незавершённый ассессмент #${error.assessmentId}. Не создавайте ассессмент повторно, пока ассессмент #${error.assessmentId} не будет удалён вручную.`,
          }
        }
      } else {
        notice.value = {
          type: 'danger',
          message: errorMessage(
            error,
            'Не удалось создать ассессмент'
          ),
        }
      }
    } finally {
      saving.value = false
    }
  }

  return {
    saving,
    createAssessment,
  }
}
