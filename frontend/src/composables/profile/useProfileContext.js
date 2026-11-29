import {
  computed,
  onScopeDispose,
  ref,
} from 'vue'

import {
  departmentsApi,
  teamsApi,
  membershipsApi,
  skillsApi,
  mentoringApi,
} from '@/api'

import {
  hasWorkspaceAccess,
} from '@/utils/accountAccess'

import {
  listFromResponse,
  uniqueNumbers,
} from '@/utils/apiData'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

import {
  getSharedLearningContextCache,
} from '@/utils/learningContextCache'

import {
  loadMentorSkillContext,
} from '@/utils/mentorSkillContext'

import {
  loadEmployeeLearningContext,
} from '@/utils/employeeLearningContext'

function emptyEmployeeInfo() {
  return {
    memberships: [],
    teams: [],
    departments: [],
    skills: [],
  }
}

function emptyMentorInfo() {
  return {
    skills: [],
    teams: [],
  }
}

function entityLabel(entity, fallback) {
  return entity?.name ?? entity?.title ?? entity?.code ?? fallback
}

function sortByLabel(items, fallback) {
  return [...items].sort((left, right) => {
    return entityLabel(left, fallback).localeCompare(
      entityLabel(right, fallback),
      'ru',
      { sensitivity: 'base' }
    )
  })
}

export function useProfileContext({
  authStore,
  router,
  redirectPath = '/profile',
}) {
  const profileRequest = createLatestRequestGuard()

  const identityLoading = ref(false)
  const employeeLoading = ref(false)
  const mentorLoading = ref(false)
  const profileError = ref('')
  const employeeError = ref('')
  const mentorError = ref('')

  const employeeInfo = ref(emptyEmployeeInfo())
  const mentorInfo = ref(emptyMentorInfo())

  const profileLoading = computed(() => {
    return (
      identityLoading.value ||
      employeeLoading.value ||
      mentorLoading.value
    )
  })

  function resetProfileContext() {
    employeeInfo.value = emptyEmployeeInfo()
    mentorInfo.value = emptyMentorInfo()
    employeeError.value = ''
    mentorError.value = ''
    employeeLoading.value = false
    mentorLoading.value = false
  }

  async function loadEmployeeContext() {
    if (!authStore.personId) {
      return emptyEmployeeInfo()
    }

    const context = await loadEmployeeLearningContext({
      personId: authStore.personId,
      membershipsApi,
      teamsApi,
      departmentsApi,
      mentoringApi,
      skillsApi,
      cache: getSharedLearningContextCache(authStore),
    })

    return {
      memberships: context.memberships,
      teams: sortByLabel(context.teams, 'Команда без названия'),
      departments: sortByLabel(context.departments, 'Департамент без названия'),
      skills: sortByLabel(context.skills, 'Навык без названия'),
    }
  }

  async function loadMentorContext() {
    if (!authStore.personId) {
      return emptyMentorInfo()
    }

    const cache = getSharedLearningContextCache(authStore)
    const { memberships: mentorMemberships, skills } =
      await loadMentorSkillContext({
        authStore,
        membershipsApi,
        skillsApi,
        cache,
      })

    if (!mentorMemberships.length) {
      return emptyMentorInfo()
    }

    /*
     * Assignment queries remain scoped by membership as required by the
     * backend. Skill references come from the shared mentor catalog.
     */
    const assignmentResponses = await Promise.all(
      mentorMemberships.map((membership) =>
        mentoringApi.getAssignments({
          skillMembershipId: membership.id,
        })
      )
    )

    const assignments = assignmentResponses.flatMap(listFromResponse)
    const teamIds = new Set(
      uniqueNumbers(assignments.map((item) => item.teamId))
    )

    let teams = []

    if (teamIds.size) {
      const fetchTeams = async () =>
        listFromResponse(await teamsApi.getAll())
      const allTeams = cache
        ? await cache.load('teams:catalog', fetchTeams, {
            ttlMs: 60_000,
          })
        : await fetchTeams()

      teams = allTeams
        .filter((team) => teamIds.has(Number(team.id)))
    }

    return {
      skills: sortByLabel(skills, 'Навык без названия'),
      teams: sortByLabel(teams, 'Команда без названия'),
    }
  }

  async function redirectAfterIdentityLoss() {
    if (!authStore.isAuthenticated) {
      await router.replace({
        name: 'login',
        query: {
          redirect: redirectPath,
        },
      })

      return true
    }

    if (!hasWorkspaceAccess(authStore)) {
      await router.replace({
        name: 'account-pending',
      })

      return true
    }

    return false
  }

  async function loadProfile({ synchronizeIdentity = false } = {}) {
    const requestId = profileRequest.begin()

    identityLoading.value =
      Boolean(synchronizeIdentity)
    profileError.value = ''
    resetProfileContext()

    try {
      /*
       * Auth bootstrap already loaded the authoritative identity before a
       * protected route can render. Reuse that store snapshot on ordinary
       * Profile mount instead of paying another /auth/me round-trip.
       *
       * Explicit "Обновить данные" remains a forced server synchronization.
       */
      if (synchronizeIdentity) {
        await authStore.refreshIdentity()
      }

      if (!profileRequest.isCurrent(requestId)) {
        return
      }

      if (await redirectAfterIdentityLoss()) {
        return
      }
    } catch {
      if (!profileRequest.isCurrent(requestId)) {
        return
      }

      if (await redirectAfterIdentityLoss()) {
        return
      }

      profileError.value =
        'Не удалось обновить данные профиля. Повторите попытку.'

      return
    } finally {
      if (profileRequest.isCurrent(requestId)) {
        identityLoading.value = false
      }
    }

    const jobs = []

    if (authStore.isEmployee) {
      employeeLoading.value = true

      jobs.push(
        loadEmployeeContext()
          .then((context) => {
            if (profileRequest.isCurrent(requestId)) {
              employeeInfo.value = context
            }
          })
          .catch(() => {
            if (profileRequest.isCurrent(requestId)) {
              employeeInfo.value = emptyEmployeeInfo()
              employeeError.value =
                'Не удалось загрузить учебный контекст сотрудника.'
            }
          })
          .finally(() => {
            if (profileRequest.isCurrent(requestId)) {
              employeeLoading.value = false
            }
          })
      )
    }

    if (authStore.isMentor) {
      mentorLoading.value = true

      jobs.push(
        loadMentorContext()
          .then((context) => {
            if (profileRequest.isCurrent(requestId)) {
              mentorInfo.value = context
            }
          })
          .catch(() => {
            if (profileRequest.isCurrent(requestId)) {
              mentorInfo.value = emptyMentorInfo()
              mentorError.value =
                'Не удалось загрузить учебный контекст наставника.'
            }
          })
          .finally(() => {
            if (profileRequest.isCurrent(requestId)) {
              mentorLoading.value = false
            }
          })
      )
    }

    await Promise.all(jobs)
  }

  onScopeDispose(() => {
    profileRequest.invalidate()
  })

  return {
    profileLoading,
    employeeLoading,
    mentorLoading,
    profileError,
    employeeError,
    mentorError,
    employeeInfo,
    mentorInfo,
    loadProfile,
  }
}
