import {
  getApiErrorMessage,
  membershipsApi,
  mentoringApi,
} from '@/api'

import {
  uniqueNumbers,
} from '@/utils/apiData'

import {
  revalidateAssignableMentorMembershipIds,
  MentorMembershipEligibilityError,
} from '@/utils/mentorMembershipEligibility'

export function useAdminMentoringAssignmentMutations({
  assignmentForm,
  assignmentIsCreate,
  assignmentSaving,
  assignmentFormError,
  assignmentValidationMessage,
  assignmentPayload,
  beginAssignmentSaving,
  finishAssignmentSaving,
  failAssignmentSaving,
  assignments,
  teams,
  teamName,
  context,
  refreshAssignments,
  showNotice,
}) {
  async function currentAssignableMembershipIds(
    membershipIds
  ) {
    return revalidateAssignableMentorMembershipIds({
      api: membershipsApi,
      membershipIds,
    })
  }

  function captureAssignmentForm() {
    return {
      ...assignmentForm,
      teamIds: Array.isArray(assignmentForm.teamIds)
        ? [...assignmentForm.teamIds]
        : [],
    }
  }

  async function ensureSelectedSkillLoadType(formSnapshot) {
    await mentoringApi
      .addLoadTypeToSkillMembership(
        Number(formSnapshot.skillMembershipId),
        {
          mentoringLoadTypeId: Number(
            formSnapshot.loadTypeId
          ),
          notes:
            'Добавлено администратором при настройке нагрузки наставников',
        }
      )
  }

  async function validateSelectedMentorMembership({
    formSnapshot,
    isCreate,
    editingAssignment,
  }) {
    const selectedId = Number(
      formSnapshot.skillMembershipId
    )

    const mentorChanged =
      !editingAssignment ||
      Number(
        editingAssignment.skillMembershipId
      ) !== selectedId

    const statusRequiresActiveMentor =
      [1, 2].includes(
        Number(formSnapshot.status)
      )

    if (
      isCreate ||
      mentorChanged ||
      statusRequiresActiveMentor
    ) {
      await currentAssignableMembershipIds([
        selectedId,
      ])
    }
  }

  async function saveAssignment() {
    if (assignmentSaving.value) {
      return
    }

    assignmentFormError.value = ''

    const validation =
      assignmentValidationMessage()

    if (validation) {
      assignmentFormError.value = validation
      return
    }

    const formSnapshot = captureAssignmentForm()
    const isCreate = Boolean(assignmentIsCreate.value)
    const contextSnapshot = {
      level: Number(context.level),
      period: Number(context.period),
      planYear: Number(context.planYear),
    }
    const availableTeamIds = new Set(
      teams.value.map((team) => Number(team.id))
    )
    const editingAssignment = isCreate
      ? null
      : assignments.value.find(
          (item) =>
            Number(item.id) ===
            Number(formSnapshot.id)
        ) ?? null

    beginAssignmentSaving()

    try {
      await validateSelectedMentorMembership({
        formSnapshot,
        isCreate,
        editingAssignment,
      })
      await ensureSelectedSkillLoadType(
        formSnapshot
      )

      if (isCreate) {
        const teamIds = uniqueNumbers(
          formSnapshot.teamIds
        )

        const results =
          await Promise.allSettled(
            teamIds.map((teamId) =>
              mentoringApi.createAssignment(
                assignmentPayload(
                  teamId,
                  formSnapshot
                )
              )
            )
          )

        const failedTeamIds = []
        let successCount = 0
        let firstError = null

        results.forEach((result, index) => {
          if (result.status === 'fulfilled') {
            successCount += 1
            return
          }

          failedTeamIds.push(
            teamIds[index]
          )
          firstError ??= result.reason
        })

        await refreshAssignments()

        if (failedTeamIds.length) {
          const failedNames = failedTeamIds
            .map(teamName)
            .join(', ')

          finishAssignmentSaving({
            close: false,
            values: {
              ...formSnapshot,
              teamIds: failedTeamIds,
            },
          })

          assignmentFormError.value =
            successCount
              ? `Создано назначений: ${successCount}. Не удалось создать для команд: ${failedNames}. ${getApiErrorMessage(firstError, '')}`.trim()
              : getApiErrorMessage(
                  firstError,
                  'Не удалось создать назначения.'
                )
          return
        }

        showNotice(
          'success',
          teamIds.length === 1
            ? 'Нагрузка наставников создана.'
            : `Создано назначений: ${teamIds.length}.`
        )

        finishAssignmentSaving({ close: true })
        return
      }

      await mentoringApi.updateAssignment(
        formSnapshot.id,
        assignmentPayload(
          formSnapshot.teamId,
          formSnapshot
        )
      )

      const movedOutOfContext =
        Number(formSnapshot.level) !==
          contextSnapshot.level ||
        Number(formSnapshot.period) !==
          contextSnapshot.period ||
        Number(formSnapshot.planYear) !==
          contextSnapshot.planYear ||
        (
          editingAssignment &&
          !availableTeamIds.has(
            Number(formSnapshot.teamId)
          )
        )

      await refreshAssignments()

      showNotice(
        'success',
        movedOutOfContext
          ? 'Назначение обновлено и перенесено в другой учебный период.'
          : 'Нагрузка наставников обновлена.'
      )

      finishAssignmentSaving({ close: true })
    } catch (error) {
      if (
        error instanceof
        MentorMembershipEligibilityError
      ) {
        assignmentFormError.value =
          'Выбранное назначение наставника больше не активно. Выберите наставника заново.'
      } else {
        assignmentFormError.value =
          getApiErrorMessage(
            error,
            isCreate
              ? 'Не удалось создать нагрузку наставников.'
              : 'Не удалось обновить нагрузку наставников.'
          )
      }

      failAssignmentSaving()
    }
  }

  return {
    saveAssignment,
  }
}
