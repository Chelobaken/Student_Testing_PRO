import {
  computed,
  ref,
} from 'vue'

import {
  getApiErrorMessage,
  membershipsApi,
  skillsApi,
  usersApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  isAssignableMentorMembership,
  isReactivatableMentorMembership,
} from '@/utils/mentorMembershipEligibility'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

const MENTOR_ROLE = 1
const MENTOR_APP_ROLE = 'MENTOR'
const ADMIN_APP_ROLE = 'ADMIN'

const SORT_OPTIONS = [
  {
    value: 'name-asc',
    label: 'Название А–Я',
  },
  {
    value: 'name-desc',
    label: 'Название Я–А',
  },
]

/**
 * Owns read-side state for the admin mentor/skill workspace.
 * Assignment mutations deliberately remain in MentorSkillsView.
 */
export function useAdminMentorSkillsData() {
  const mentors = ref([])
  const skills = ref([])
  const memberships = ref([])

  const mentorId = ref('')
  const searchQuery = ref('')
  const sortMode = ref('name-asc')

  const loadingBase = ref(false)
  const loadingMemberships = ref(false)

  const notice = ref({
    type: 'info',
    message: '',
  })

  const baseRequest = createLatestRequestGuard()
  const membershipsRequest = createLatestRequestGuard()

  const loading = computed(() => {
    return (
      loadingBase.value ||
      loadingMemberships.value
    )
  })

  function showNotice(type, message) {
    notice.value = {
      type,
      message,
    }
  }

  function clearNotice() {
    notice.value.message = ''
  }

  function personName(person) {
    return (
      [
        person?.lastName,
        person?.firstName,
        person?.middleName,
      ]
        .filter(Boolean)
        .join(' ')
        .trim() ||
      person?.fullName ||
      'Наставник'
    )
  }

  function mergePeopleById(...peopleLists) {
    const peopleById = new Map()

    peopleLists
      .flat()
      .forEach((person) => {
        if (person?.id) {
          peopleById.set(
            Number(person.id),
            person
          )
        }
      })

    return [
      ...peopleById.values(),
    ]
  }

  const mentorOptions = computed(() => {
    return mentors.value.map(
      (mentor) => {
        const email = String(
          mentor?.email ?? ''
        ).trim()

        return {
          value: String(mentor.id),
          label: email
            ? `${personName(mentor)} · ${email}`
            : personName(mentor),
        }
      }
    )
  })

  const selectedMentor = computed(() => {
    return mentors.value.find(
      (item) =>
        Number(item.id) ===
        Number(mentorId.value)
    ) ?? null
  })

  const mentorMemberships = computed(() => {
    const selectedId =
      Number(mentorId.value)

    if (!selectedId) {
      return []
    }

    return memberships.value.filter(
      (item) =>
        Number(item.personId) === selectedId &&
        isAssignableMentorMembership(item)
    )
  })

  const pausedMentorMemberships = computed(() => {
    const selectedId =
      Number(mentorId.value)

    if (!selectedId) {
      return []
    }

    return memberships.value.filter(
      (item) =>
        Number(item.personId) === selectedId &&
        isReactivatableMentorMembership(item)
    )
  })

  const activeMembershipBySkillId = computed(() => {
    return new Map(
      mentorMemberships.value.map(
        (membership) => [
          Number(membership.skillId),
          membership,
        ]
      )
    )
  })

  const pausedMembershipBySkillId = computed(() => {
    return new Map(
      pausedMentorMemberships.value.map(
        (membership) => [
          Number(membership.skillId),
          membership,
        ]
      )
    )
  })

  const assignedSkills = computed(() => {
    return mentorMemberships.value
      .map((membership) => {
        const skill = skills.value.find(
          (item) =>
            Number(item.id) ===
            Number(membership.skillId)
        )

        return skill
          ? {
              ...skill,
              membership,
            }
          : null
      })
      .filter(Boolean)
  })

  const availableSkills = computed(() => {
    return skills.value
      .filter(
        (skill) =>
          !activeMembershipBySkillId.value.has(
            Number(skill.id)
          )
      )
      .map((skill) => ({
        ...skill,
        pausedMembership:
          pausedMembershipBySkillId.value.get(
            Number(skill.id)
          ) ?? null,
      }))
  })

  const hasActiveFilters = computed(() => {
    return Boolean(searchQuery.value.trim()) ||
      sortMode.value !== 'name-asc'
  })

  const filteredAssignedSkills = computed(() => {
    return filterAndSortSkills(
      assignedSkills.value
    )
  })

  const filteredAvailableSkills = computed(() => {
    return filterAndSortSkills(
      availableSkills.value
    )
  })

  const filterResultText = computed(() => {
    return (
      `Назначено: ${filteredAssignedSkills.value.length} из ${assignedSkills.value.length}. ` +
      `Доступно: ${filteredAvailableSkills.value.length} из ${availableSkills.value.length}.`
    )
  })

  function normalizedSearch() {
    return searchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')
  }

  function skillMatchesSearch(skill, query) {
    if (!query) {
      return true
    }

    return [
      skill?.name,
      skill?.description,
      skill?.membership?.notes,
      skill?.pausedMembership?.notes,
    ]
      .filter(
        (value) =>
          value !== null &&
          value !== undefined
      )
      .join(' ')
      .toLocaleLowerCase('ru-RU')
      .includes(query)
  }

  function filterAndSortSkills(source) {
    const query = normalizedSearch()

    const result = source.filter(
      (skill) =>
        skillMatchesSearch(
          skill,
          query
        )
    )

    return [...result].sort(
      (left, right) => {
        const comparison = String(
          left?.name ?? ''
        ).localeCompare(
          String(right?.name ?? ''),
          'ru'
        )

        return sortMode.value ===
          'name-desc'
          ? -comparison
          : comparison
      }
    )
  }

  function resetFilters() {
    searchQuery.value = ''
    sortMode.value = 'name-asc'
  }

  async function loadBaseData() {
    const requestId = baseRequest.begin()
    loadingBase.value = true

    try {
      const [
        mentorsResponse,
        adminsResponse,
        skillsResponse,
      ] = await Promise.all([
        usersApi.getPeople({
          role: MENTOR_APP_ROLE,
        }),
        usersApi.getPeople({
          role: ADMIN_APP_ROLE,
        }),
        skillsApi.getAll(),
      ])

      if (!baseRequest.isCurrent(requestId)) {
        return false
      }

      mentors.value =
        mergePeopleById(
          listFromResponse(
            mentorsResponse
          ),
          listFromResponse(
            adminsResponse
          )
        ).sort(
          (left, right) =>
            personName(left).localeCompare(
              personName(right),
              'ru'
            )
        )

      skills.value =
        listFromResponse(
          skillsResponse
        ).sort(
          (left, right) =>
            String(
              left?.name ?? ''
            ).localeCompare(
              String(
                right?.name ?? ''
              ),
              'ru'
            )
        )

      if (
        !mentorId.value &&
        mentors.value.length
      ) {
        mentorId.value = String(
          mentors.value[0].id
        )
      }

      return true
    } catch (error) {
      if (!baseRequest.isCurrent(requestId)) {
        return false
      }

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить наставников и навыки.'
        )
      )
      return false
    } finally {
      if (baseRequest.isCurrent(requestId)) {
        loadingBase.value = false
      }
    }
  }

  async function loadMemberships() {
    const requestId =
      membershipsRequest.begin()

    loadingMemberships.value = true

    try {
      const response =
        await membershipsApi
          .getSkillMemberships({
            activeOnly: true,
          })

      if (
        !membershipsRequest.isCurrent(
          requestId
        )
      ) {
        return false
      }

      memberships.value =
        listFromResponse(response)
          .filter(
            (item) =>
              Number(item.role) ===
              MENTOR_ROLE
          )
      return true
    } catch (error) {
      if (
        !membershipsRequest.isCurrent(
          requestId
        )
      ) {
        return false
      }

      memberships.value = []

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить назначения наставников.'
        )
      )
      return false
    } finally {
      if (
        membershipsRequest.isCurrent(
          requestId
        )
      ) {
        loadingMemberships.value = false
      }
    }
  }

  return {
    sortOptions: SORT_OPTIONS,
    mentors,
    skills,
    memberships,
    mentorId,
    searchQuery,
    sortMode,
    loadingBase,
    loadingMemberships,
    loading,
    notice,
    mentorOptions,
    selectedMentor,
    mentorMemberships,
    pausedMentorMemberships,
    assignedSkills,
    availableSkills,
    hasActiveFilters,
    filteredAssignedSkills,
    filteredAvailableSkills,
    filterResultText,
    showNotice,
    clearNotice,
    personName,
    resetFilters,
    loadBaseData,
    loadMemberships,
  }
}
