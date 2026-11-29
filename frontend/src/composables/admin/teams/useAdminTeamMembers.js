import {
  computed,
  ref,
} from 'vue'

import {
  getApiErrorMessage,
  membershipsApi,
  usersApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

const EMPLOYEE_TEAM_ROLE = 1
const ACTIVE_MEMBERSHIP_STATUS = 1
const PAUSED_MEMBERSHIP_STATUS = 2
const REMOVED_MEMBERSHIP_STATUS = 3
const EMPLOYEE_APP_ROLE = 'EMPLOYEE'

export function useAdminTeamMembers() {
  const membersDrawerVisible = ref(false)
  const membersTeam = ref(null)
  const teamMemberships = ref([])
  const people = ref([])
  const employees = ref([])
  const membersLoading = ref(false)
  const memberSearch = ref('')
  const addingPersonId = ref(null)

  const memberNotice = ref({
    type: 'info',
    message: '',
  })

  const memberRemoveTarget = ref(null)
  const memberRemoveConfirmVisible = ref(false)
  const removingMembershipId = ref(null)
  const memberRemoveError = ref('')

  let membersLoadSequence = 0

  const currentEmployeeMemberships = computed(() => {
    return teamMemberships.value
      .filter((membership) => (
        Number(membership.role) === EMPLOYEE_TEAM_ROLE &&
        Number(membership.status) === ACTIVE_MEMBERSHIP_STATUS &&
        !membership.removedAtUtc
      ))
      .sort((left, right) =>
        personName(personById(left.personId)).localeCompare(
          personName(personById(right.personId)),
          'ru'
        )
      )
  })

  const currentEmployeePersonIds = computed(() => {
    return new Set(
      currentEmployeeMemberships.value.map(
        (membership) => Number(membership.personId)
      )
    )
  })

  const availableEmployees = computed(() => {
    return employees.value
      .filter((person) =>
        !currentEmployeePersonIds.value.has(Number(person.id))
      )
      .sort((left, right) =>
        personName(left).localeCompare(personName(right), 'ru')
      )
  })

  const normalizedMemberSearch = computed(() => {
    return memberSearch.value
      .trim()
      .toLocaleLowerCase('ru-RU')
  })

  const filteredCurrentEmployeeMemberships = computed(() => {
    const query = normalizedMemberSearch.value

    if (!query) {
      return currentEmployeeMemberships.value
    }

    return currentEmployeeMemberships.value.filter((membership) =>
      personMatchesSearch(personById(membership.personId), query)
    )
  })

  const filteredAvailableEmployees = computed(() => {
    const query = normalizedMemberSearch.value

    if (!query) {
      return availableEmployees.value
    }

    return availableEmployees.value.filter((person) =>
      personMatchesSearch(person, query)
    )
  })

  const membersDrawerTitle = computed(() => {
    if (!membersTeam.value) {
      return 'Состав команды'
    }

    return `Состав команды ${membersTeam.value.code || membersTeam.value.name}`
  })

  const membersBusy = computed(() => (
    membersLoading.value ||
    addingPersonId.value !== null ||
    removingMembershipId.value !== null
  ))

  const memberResultText = computed(() => {
    return (
      `В команде: ${filteredCurrentEmployeeMemberships.value.length} из ${currentEmployeeMemberships.value.length}; ` +
      `доступно: ${filteredAvailableEmployees.value.length} из ${availableEmployees.value.length}`
    )
  })

  function personById(personId) {
    return people.value.find(
      (person) => Number(person.id) === Number(personId)
    ) ?? null
  }

  function personName(person) {
    if (!person) {
      return 'Профиль участника недоступен'
    }

    const name = [
      person.lastName,
      person.firstName,
    ]
      .filter(Boolean)
      .join(' ')
      .trim()

    return name || person.email || 'Профиль участника недоступен'
  }

  function personContact(person) {
    if (!person) {
      return ''
    }

    return [person.email, person.phone]
      .filter(Boolean)
      .join(' · ')
  }

  function personMatchesSearch(person, query) {
    if (!query) {
      return true
    }

    const haystack = [
      personName(person),
      person?.email,
      person?.phone,
    ]
      .filter(Boolean)
      .join(' ')
      .toLocaleLowerCase('ru-RU')

    return haystack.includes(query)
  }

  function pausedEmployeeMembership(personId) {
    return teamMemberships.value.find((membership) => (
      Number(membership.personId) === Number(personId) &&
      Number(membership.role) === EMPLOYEE_TEAM_ROLE &&
      Number(membership.status) === PAUSED_MEMBERSHIP_STATUS &&
      !membership.removedAtUtc
    )) ?? null
  }

  function availableEmployeeActionLabel(person) {
    return pausedEmployeeMembership(person?.id)
      ? 'Вернуть в команду'
      : 'Добавить'
  }

  function clearMemberNotice() {
    memberNotice.value.message = ''
  }

  function showMemberNotice(type, message) {
    memberNotice.value = {
      type,
      message,
    }
  }

  function resetMemberSearch() {
    memberSearch.value = ''
  }

  function isCurrentMemberTeam(teamId) {
    return Number(membersTeam.value?.id) === Number(teamId)
  }

  async function loadTeamMembers(teamId, { quiet = false } = {}) {
    const normalizedTeamId = Number(teamId)

    if (!Number.isFinite(normalizedTeamId) || normalizedTeamId <= 0) {
      return
    }

    const requestId = ++membersLoadSequence

    if (!quiet) {
      membersLoading.value = true
      clearMemberNotice()
    }

    try {
      const [
        membershipsResponse,
        peopleResponse,
        employeesResponse,
      ] = await Promise.all([
        membershipsApi.getTeamMemberships({
          teamId: normalizedTeamId,
          activeOnly: false,
        }),
        usersApi.getPeople(),
        usersApi.getPeople({
          role: EMPLOYEE_APP_ROLE,
        }),
      ])

      if (
        requestId !== membersLoadSequence ||
        Number(membersTeam.value?.id) !== normalizedTeamId
      ) {
        return
      }

      teamMemberships.value = listFromResponse(membershipsResponse)
      people.value = listFromResponse(peopleResponse)
      employees.value = listFromResponse(employeesResponse)
    } catch (error) {
      if (requestId !== membersLoadSequence) {
        return
      }

      showMemberNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить состав команды'
        )
      )
    } finally {
      if (requestId === membersLoadSequence) {
        membersLoading.value = false
      }
    }
  }

  async function openTeamMembers(team) {
    membersTeam.value = team
    memberSearch.value = ''
    teamMemberships.value = []
    people.value = []
    employees.value = []
    clearMemberNotice()
    membersDrawerVisible.value = true

    await loadTeamMembers(team.id)
  }

  function resetMembersDrawer() {
    if (membersBusy.value) {
      return
    }

    membersLoadSequence += 1
    membersTeam.value = null
    teamMemberships.value = []
    people.value = []
    employees.value = []
    memberSearch.value = ''
    clearMemberNotice()
  }

  async function addEmployeeToTeam(person) {
    const teamId = Number(membersTeam.value?.id)
    const personId = Number(person?.id)

    if (
      !Number.isFinite(teamId) || teamId <= 0 ||
      !Number.isFinite(personId) || personId <= 0 ||
      addingPersonId.value !== null
    ) {
      return
    }

    addingPersonId.value = personId
    clearMemberNotice()

    try {
      const pausedMembership = pausedEmployeeMembership(personId)

      if (pausedMembership) {
        await membershipsApi.updateTeamMembershipStatus(
          pausedMembership.id,
          { status: ACTIVE_MEMBERSHIP_STATUS }
        )
      } else {
        await membershipsApi.addPersonToTeam(
          teamId,
          {
            personId,
            role: EMPLOYEE_TEAM_ROLE,
            notes: null,
          }
        )
      }

      await loadTeamMembers(teamId, { quiet: true })

      if (!isCurrentMemberTeam(teamId)) {
        return
      }

      showMemberNotice(
        'success',
        pausedMembership
          ? `${personName(person)} снова в составе команды.`
          : `${personName(person)} добавлен в команду.`
      )
    } catch (error) {
      if (!isCurrentMemberTeam(teamId)) {
        return
      }

      showMemberNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось добавить сотрудника в команду'
        )
      )
    } finally {
      addingPersonId.value = null
    }
  }

  function requestRemoveMember(membership) {
    memberRemoveTarget.value = {
      membership,
      person: personById(membership.personId),
    }
    memberRemoveError.value = ''
    memberRemoveConfirmVisible.value = true
  }

  function closeMemberRemoveDialog() {
    if (removingMembershipId.value !== null) {
      return
    }

    memberRemoveConfirmVisible.value = false
    memberRemoveTarget.value = null
    memberRemoveError.value = ''
  }

  async function removeEmployeeFromTeam() {
    const target = memberRemoveTarget.value
    const membership = target?.membership
    const teamId = Number(membersTeam.value?.id)

    if (
      !membership ||
      !Number.isFinite(teamId) || teamId <= 0 ||
      removingMembershipId.value !== null
    ) {
      return
    }

    const targetMembershipId = Number(membership.id)
    const targetPersonName = personName(target.person)

    removingMembershipId.value = targetMembershipId
    memberRemoveError.value = ''

    try {
      await membershipsApi.updateTeamMembershipStatus(
        targetMembershipId,
        { status: REMOVED_MEMBERSHIP_STATUS }
      )

      await loadTeamMembers(teamId, { quiet: true })

      if (!isCurrentMemberTeam(teamId)) {
        return
      }

      if (
        Number(memberRemoveTarget.value?.membership?.id) ===
        targetMembershipId
      ) {
        memberRemoveConfirmVisible.value = false
        memberRemoveTarget.value = null
      }

      showMemberNotice(
        'success',
        `${targetPersonName} убран из команды.`
      )
    } catch (error) {
      if (!isCurrentMemberTeam(teamId)) {
        return
      }

      memberRemoveError.value = getApiErrorMessage(
        error,
        'Не удалось убрать сотрудника из команды'
      )
    } finally {
      if (removingMembershipId.value === targetMembershipId) {
        removingMembershipId.value = null
      }
    }
  }

  return {
    membersDrawerVisible,
    membersTeam,
    teamMemberships,
    people,
    employees,
    membersLoading,
    memberSearch,
    addingPersonId,
    memberNotice,
    memberRemoveTarget,
    memberRemoveConfirmVisible,
    removingMembershipId,
    memberRemoveError,
    currentEmployeeMemberships,
    availableEmployees,
    filteredCurrentEmployeeMemberships,
    filteredAvailableEmployees,
    membersDrawerTitle,
    membersBusy,
    memberResultText,
    personById,
    personName,
    personContact,
    pausedEmployeeMembership,
    availableEmployeeActionLabel,
    clearMemberNotice,
    resetMemberSearch,
    loadTeamMembers,
    openTeamMembers,
    resetMembersDrawer,
    addEmployeeToTeam,
    requestRemoveMember,
    closeMemberRemoveDialog,
    removeEmployeeFromTeam,
  }
}
