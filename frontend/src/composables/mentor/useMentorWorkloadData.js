import { ref, watch } from 'vue'
import { getApiErrorMessage, teamsApi, mentoringApi } from '@/api'
import { listFromResponse } from '@/utils/apiData'
import { createAbortableRequestGuard } from '@/utils/latestRequest'
import {
  getSharedLearningContextCache,
  REFERENCE_TTL_MS,
} from '@/utils/learningContextCache'

/** Loads only the mentor's existing assignments for the selected period. */
export function useMentorWorkloadData({
  skillMemberships,
  loadMentorSkills,
  authStore = null,
}) {
  const level = ref(1)
  const period = ref(1)
  const planYear = ref(new Date().getFullYear())
  const assignments = ref([])
  const loadTypes = ref([])
  const loading = ref(false)
  const initialized = ref(false)
  const notice = ref({ type: 'info', message: '' })
  const assignmentsRequest = createAbortableRequestGuard()
  let disposed = false

  async function loadLoadTypes() {
    const response =
      await mentoringApi.getLoadTypes()

    if (!disposed) {
      loadTypes.value = listFromResponse(response)
    }
  }

  async function refreshAssignments() {
    if (!initialized.value || disposed) {
      return
    }

    const { requestId, signal } =
      assignmentsRequest.begin()

    const periodContext = {
      level: Number(
        level.value
      ),
      period: Number(
        period.value
      ),
      planYear: Number(
        planYear.value
      ),
    }

    const membershipSnapshot =
      skillMemberships.value.map(
        (membership) => ({
          ...membership,
        })
      )

    loading.value = true
    notice.value.message = ''

    try {
      if (!membershipSnapshot.length) {
        if (
          assignmentsRequest.isCurrent(
            requestId
          )
        ) {
          assignments.value = []
        }

        return
      }

      const responses = await Promise.all(
        membershipSnapshot.map(
          (membership) =>
            mentoringApi.getAssignments(
              {
                skillMembershipId:
                  membership.id,
                ...periodContext,
              },
              { signal }
            )
        )
      )

      if (
        !assignmentsRequest.isCurrent(
          requestId
        )
      ) {
        return
      }

      const rawAssignments = responses
        .flatMap(listFromResponse)
        .filter(
          (item, index, items) =>
            items.findIndex(
              (other) =>
                Number(other.id) ===
                Number(item.id)
            ) === index
        )

      const teamIds = [
        ...new Set(
          rawAssignments
            .map((item) =>
              Number(item.teamId)
            )
            .filter(Boolean)
        ),
      ]

      const cache =
        getSharedLearningContextCache(
          authStore
        )

      const teams =
        await Promise.all(
          teamIds.map(
            async (teamId) => {
              const loadTeam = async () =>
                (
                  await teamsApi.getById(
                    teamId
                  )
                ).data

              return cache
                ? cache.load(
                    `team:${teamId}`,
                    loadTeam,
                    {
                      ttlMs:
                        REFERENCE_TTL_MS,
                    }
                  )
                : loadTeam()
            }
          )
        )

      if (
        !assignmentsRequest.isCurrent(
          requestId
        )
      ) {
        return
      }

      const teamsById = new Map(
        teams
          .filter(Boolean)
          .map((team) => [
            Number(team.id),
            team,
          ])
      )

      assignments.value =
        rawAssignments.map(
          (item) => ({
            ...item,
            teamName:
              teamsById.get(
                Number(item.teamId)
              )?.name ?? null,
            teamCode:
              teamsById.get(
                Number(item.teamId)
              )?.code ?? null,
          })
        )
    } catch (error) {
      if (
        !assignmentsRequest.isCurrent(
          requestId
        )
      ) {
        return
      }

      notice.value = {
        type: 'danger',
        message: getApiErrorMessage(
          error,
          'Не удалось загрузить назначенную нагрузку наставников.'
        ),
      }
    } finally {
      if (
        assignmentsRequest.isCurrent(
          requestId
        )
      ) {
        loading.value = false
      }
    }
  }
  const stopPeriodWatch = watch(
    [level, period, planYear],
    () => refreshAssignments()
  )

  async function initialize() {
    try {
      await Promise.all([
        loadMentorSkills(),
        loadLoadTypes(),
      ])

      if (disposed) return
      initialized.value = true
      await refreshAssignments()
    } catch (error) {
      if (disposed) return
      initialized.value = true
      notice.value = {
        type: 'danger',
        message: getApiErrorMessage(
          error,
          'Не удалось загрузить данные наставника.'
        ),
      }
    }
  }

  function dispose() {
    disposed = true
    stopPeriodWatch()
    assignmentsRequest.invalidate()
  }

  return {
    level,
    period,
    planYear,
    assignments,
    loadTypes,
    loading,
    notice,
    refreshAssignments,
    initialize,
    dispose,
  }
}
