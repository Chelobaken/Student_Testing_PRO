import {
  computed,
  reactive,
  ref,
} from 'vue'

import {
  departmentsApi,
  getApiErrorMessage,
  teamsApi,
  membershipsApi,
  mentoringApi,
  usersApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

const MENTOR_ROLE = 1

export const ADMIN_MENTORING_STATUS_LABELS = {
  1: 'Активно',
  2: 'Черновик',
  3: 'Закрыто',
  4: 'В паузе',
}

export const ADMIN_MENTORING_STATUS_OPTIONS = Object.entries(
  ADMIN_MENTORING_STATUS_LABELS
).map(([value, label]) => ({
  value: String(value),
  label,
}))

export const ADMIN_MENTORING_COURSE_OPTIONS = Array.from(
  { length: 6 },
  (_, index) => ({
    value: String(index + 1),
    label: String(index + 1),
  })
)

export const ADMIN_MENTORING_PERIOD_OPTIONS = [
  { value: '1', label: '1' },
  { value: '2', label: '2' },
]

export const ADMIN_MENTORING_SORT_OPTIONS = [
  { value: 'skill-asc', label: 'Навык А–Я' },
  { value: 'mentor-asc', label: 'Наставник А–Я' },
  { value: 'team-asc', label: 'Команда А–Я' },
  { value: 'hours-desc', label: 'Часы: больше → меньше' },
]

/**
 * Owns the read-side of the admin mentoring workload workspace:
 * reference dictionaries, department/period context, assignment list,
 * filters/presentation helpers and stale-request protection.
 * Assignment/load-type mutations deliberately stay in MentoringAssignmentsView.
 */
export function useAdminMentoringAssignmentsData() {
  const departments = ref([])
  const departmentSkills = ref([])
  const teams = ref([])
  const people = ref([])
  const mentorMemberships = ref([])
  const assignments = ref([])
  const loadTypes = ref([])

  const loadingBase = ref(false)
  const loadingContext = ref(false)
  const loadingAssignments = ref(false)
  const initialized = ref(false)

  const baseRequest = createLatestRequestGuard()
  const contextRequest = createLatestRequestGuard()
  const assignmentsRequest = createLatestRequestGuard()

  const context = reactive({
    departmentId: '',
    level: '1',
    period: '1',
    planYear: String(new Date().getFullYear()),
  })

  const searchQuery = ref('')
  const skillFilter = ref('all')
  const mentorFilter = ref('all')
  const teamFilter = ref('all')
  const loadTypeFilter = ref('all')
  const statusFilter = ref('all')
  const sortMode = ref('skill-asc')

  const notice = ref({
    type: 'info',
    message: '',
  })

  const loading = computed(() => (
    loadingBase.value ||
    loadingContext.value ||
    loadingAssignments.value
  ))

  const selectedDepartment = computed(() => {
    return departments.value.find(
      (item) =>
        Number(item.id) === Number(context.departmentId)
    ) ?? null
  })

  const departmentOptions = computed(() => {
    return departments.value.map((department) => ({
      value: String(department.id),
      label: department.name,
    }))
  })

  const skillOptions = computed(() => {
    return departmentSkills.value.map((skill) => ({
      value: String(skill.id),
      label: skill.name,
    }))
  })

  const teamOptions = computed(() => {
    return teams.value.map((team) => ({
      value: String(team.id),
      label: team.code
        ? `${team.name} · ${team.code}`
        : team.name,
    }))
  })

  const loadTypeOptions = computed(() => {
    return loadTypes.value.map((loadType) => ({
      value: String(loadType.id),
      label: loadType.name,
    }))
  })

  const assignmentSkillFilterOptions = computed(() => [
    { value: 'all', label: 'Все навыки' },
    ...skillOptions.value,
  ])

  const assignmentTeamFilterOptions = computed(() => [
    { value: 'all', label: 'Все команды' },
    ...teamOptions.value,
  ])

  const assignmentLoadTypeFilterOptions = computed(() => [
    { value: 'all', label: 'Все типы' },
    ...loadTypeOptions.value,
  ])

  const assignmentStatusFilterOptions = [
    { value: 'all', label: 'Все статусы' },
    ...ADMIN_MENTORING_STATUS_OPTIONS,
  ]

  function personById(personId) {
    return people.value.find(
      (item) => Number(item.id) === Number(personId)
    ) ?? null
  }

  function personLabel(personId) {
    const person = personById(personId)

    if (!person) {
      return 'Наставник'
    }

    return (
      [
        person.lastName,
        person.firstName,
        person.middleName,
      ]
        .filter(Boolean)
        .join(' ')
        .trim() ||
      person.fullName ||
      'Наставник'
    )
  }

  function mentorMembershipLabel(membership) {
    const person = personById(membership?.personId)
    const name = personLabel(membership?.personId)
    const email = String(person?.email ?? '').trim()

    return email ? `${name} · ${email}` : name
  }

  function skillName(skillId) {
    return (
      departmentSkills.value.find(
        (item) => Number(item.id) === Number(skillId)
      )?.name ?? 'Навык'
    )
  }

  function teamName(teamId) {
    const team = teams.value.find(
      (item) => Number(item.id) === Number(teamId)
    )

    if (!team) {
      return 'Команда'
    }

    return team.code
      ? `${team.name} · ${team.code}`
      : team.name
  }

  function membershipById(id) {
    return mentorMemberships.value.find(
      (item) => Number(item.id) === Number(id)
    ) ?? null
  }

  function loadTypeName(loadTypeId) {
    return (
      loadTypes.value.find(
        (item) => Number(item.id) === Number(loadTypeId)
      )?.name ?? 'Тип нагрузки'
    )
  }

  function assignmentSkillName(assignment) {
    const membership = membershipById(
      assignment?.skillMembershipId
    )

    return skillName(membership?.skillId)
  }

  function mentorNameForAssignment(assignment) {
    const membership = membershipById(
      assignment?.skillMembershipId
    )

    return personLabel(membership?.personId)
  }

  const assignmentMentorFilterOptions = computed(() => {
    const seenPeople = new Set()
    const result = []

    assignments.value.forEach((assignment) => {
      const membership = membershipById(
        assignment.skillMembershipId
      )
      const personId = Number(membership?.personId)

      if (!personId || seenPeople.has(personId)) {
        return
      }

      seenPeople.add(personId)
      result.push({
        value: String(personId),
        label: personLabel(personId),
      })
    })

    result.sort((left, right) =>
      left.label.localeCompare(right.label, 'ru')
    )

    return [
      { value: 'all', label: 'Все наставники' },
      ...result,
    ]
  })

  const activeAssignments = computed(() => {
    return assignments.value.filter(
      (item) => Number(item.status) === 1
    )
  })

  const summary = computed(() => ({
    assignments: assignments.value.length,
    active: activeAssignments.value.length,
    hours: activeAssignments.value.reduce(
      (sum, item) => sum + Number(item.hoursPerWeek ?? 0),
      0
    ),
    mentors: new Set(
      activeAssignments.value
        .map((item) =>
          membershipById(item.skillMembershipId)?.personId
        )
        .filter(Boolean)
        .map(Number)
    ).size,
  }))

  const hasActiveFilters = computed(() => {
    return (
      Boolean(searchQuery.value.trim()) ||
      skillFilter.value !== 'all' ||
      mentorFilter.value !== 'all' ||
      teamFilter.value !== 'all' ||
      loadTypeFilter.value !== 'all' ||
      statusFilter.value !== 'all' ||
      sortMode.value !== 'skill-asc'
    )
  })

  const filteredAssignments = computed(() => {
    const query = searchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')

    const result = assignments.value.filter((assignment) => {
      const membership = membershipById(
        assignment.skillMembershipId
      )
      const skillId = Number(membership?.skillId)
      const personId = Number(membership?.personId)

      if (
        skillFilter.value !== 'all' &&
        String(skillId) !== skillFilter.value
      ) {
        return false
      }

      if (
        mentorFilter.value !== 'all' &&
        String(personId) !== mentorFilter.value
      ) {
        return false
      }

      if (
        teamFilter.value !== 'all' &&
        String(assignment.teamId) !== teamFilter.value
      ) {
        return false
      }

      if (
        loadTypeFilter.value !== 'all' &&
        String(assignment.loadTypeId) !== loadTypeFilter.value
      ) {
        return false
      }

      if (
        statusFilter.value !== 'all' &&
        String(assignment.status) !== statusFilter.value
      ) {
        return false
      }

      if (!query) {
        return true
      }

      return [
        skillName(skillId),
        personLabel(personId),
        teamName(assignment.teamId),
        loadTypeName(assignment.loadTypeId),
        ADMIN_MENTORING_STATUS_LABELS[Number(assignment.status)],
        assignment.notes,
        assignment.hoursPerWeek,
      ]
        .filter((value) => value !== null && value !== undefined)
        .join(' ')
        .toLocaleLowerCase('ru-RU')
        .includes(query)
    })

    return [...result].sort((left, right) => {
      if (sortMode.value === 'hours-desc') {
        return (
          Number(right.hoursPerWeek ?? 0) -
          Number(left.hoursPerWeek ?? 0)
        )
      }

      if (sortMode.value === 'mentor-asc') {
        return mentorNameForAssignment(left).localeCompare(
          mentorNameForAssignment(right),
          'ru'
        )
      }

      if (sortMode.value === 'team-asc') {
        return teamName(left.teamId).localeCompare(
          teamName(right.teamId),
          'ru'
        )
      }

      return assignmentSkillName(left).localeCompare(
        assignmentSkillName(right),
        'ru'
      )
    })
  })

  const filterResultText = computed(() => {
    return `Показано: ${filteredAssignments.value.length} из ${assignments.value.length}`
  })

  function statusVariant(status) {
    const normalized = Number(status)

    if (normalized === 1) {
      return 'success'
    }

    if (normalized === 4) {
      return 'warning'
    }

    if (normalized === 3) {
      return 'secondary'
    }

    return 'info'
  }

  function formatHours(value) {
    const number = Number(value ?? 0)

    if (!Number.isFinite(number)) {
      return '0'
    }

    return number.toLocaleString('ru-RU', {
      minimumFractionDigits: 0,
      maximumFractionDigits: 2,
    })
  }

  function assignmentPeriodLabel(assignment) {
    return (
      `${assignment.planYear}, ` +
      `${assignment.level} курс, ` +
      `${assignment.period} период`
    )
  }

  function showNotice(type, message) {
    notice.value = {
      type,
      message,
    }
  }

  function clearNotice() {
    notice.value.message = ''
  }

  function resetFilters() {
    searchQuery.value = ''
    skillFilter.value = 'all'
    mentorFilter.value = 'all'
    teamFilter.value = 'all'
    loadTypeFilter.value = 'all'
    statusFilter.value = 'all'
    sortMode.value = 'skill-asc'
  }

  function teamSortLabel(team) {
    return `${team?.name ?? ''} ${team?.code ?? ''}`
  }

  async function reloadLoadTypes() {
    const response = await mentoringApi.getLoadTypes()

    loadTypes.value = listFromResponse(response).sort((left, right) =>
      String(left.name ?? '').localeCompare(
        String(right.name ?? ''),
        'ru'
      )
    )
  }

  async function loadBaseData() {
    const requestId = baseRequest.begin()
    loadingBase.value = true

    try {
      const [
        departmentsResponse,
        peopleResponse,
        membershipsResponse,
        loadTypesResponse,
      ] = await Promise.all([
        departmentsApi.getAll(),
        usersApi.getPeople(),
        membershipsApi.getSkillMemberships({
          activeOnly: false,
        }),
        mentoringApi.getLoadTypes(),
      ])

      if (!baseRequest.isCurrent(requestId)) {
        return false
      }

      departments.value = listFromResponse(departmentsResponse).sort(
        (left, right) =>
          String(left.name ?? '').localeCompare(
            String(right.name ?? ''),
            'ru'
          )
      )

      people.value = listFromResponse(peopleResponse)

      mentorMemberships.value = listFromResponse(
        membershipsResponse
      ).filter((item) => Number(item.role) === MENTOR_ROLE)

      loadTypes.value = listFromResponse(loadTypesResponse).sort(
        (left, right) =>
          String(left.name ?? '').localeCompare(
            String(right.name ?? ''),
            'ru'
          )
      )

      if (
        !departments.value.some(
          (item) => String(item.id) === String(context.departmentId)
        )
      ) {
        context.departmentId = departments.value[0]?.id
          ? String(departments.value[0].id)
          : ''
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
          'Не удалось загрузить справочники нагрузки наставников.'
        )
      )
      return false
    } finally {
      if (baseRequest.isCurrent(requestId)) {
        loadingBase.value = false
      }
    }
  }

  async function loadDepartmentContext() {
    const requestId = contextRequest.begin()
    assignmentsRequest.invalidate()

    const departmentId = Number(context.departmentId)

    departmentSkills.value = []
    teams.value = []
    assignments.value = []

    if (!departmentId) {
      loadingContext.value = false
      return false
    }

    loadingContext.value = true

    try {
      const [skillsResponse, teamsResponse] = await Promise.all([
        departmentsApi.getSkills(departmentId),
        teamsApi.getAll({ departmentId }),
      ])

      if (!contextRequest.isCurrent(requestId)) {
        return false
      }

      departmentSkills.value = listFromResponse(skillsResponse).sort(
        (left, right) =>
          String(left.name ?? '').localeCompare(
            String(right.name ?? ''),
            'ru'
          )
      )

      teams.value = listFromResponse(teamsResponse).sort(
        (left, right) =>
          teamSortLabel(left).localeCompare(
            teamSortLabel(right),
            'ru'
          )
      )

      resetFilters()
      await refreshAssignments()
      return true
    } catch (error) {
      if (!contextRequest.isCurrent(requestId)) {
        return false
      }

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить данные выбранного департамента.'
        )
      )
      return false
    } finally {
      if (contextRequest.isCurrent(requestId)) {
        loadingContext.value = false
      }
    }
  }

  async function refreshAssignments() {
    const requestId = assignmentsRequest.begin()
    const departmentId = Number(context.departmentId)
    const planYear = Number(context.planYear)

    if (!departmentId || !planYear || planYear < 2000) {
      assignments.value = []
      loadingAssignments.value = false
      return false
    }

    loadingAssignments.value = true

    try {
      const response = await mentoringApi.getAssignments({
        departmentId,
        level: Number(context.level),
        period: Number(context.period),
        planYear,
      })

      if (!assignmentsRequest.isCurrent(requestId)) {
        return false
      }

      assignments.value = listFromResponse(response)
      return true
    } catch (error) {
      if (!assignmentsRequest.isCurrent(requestId)) {
        return false
      }

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить нагрузку наставников.'
        )
      )
      return false
    } finally {
      if (assignmentsRequest.isCurrent(requestId)) {
        loadingAssignments.value = false
      }
    }
  }

  async function reloadAll() {
    clearNotice()
    await loadBaseData()

    if (context.departmentId) {
      await loadDepartmentContext()
    }
  }

  return {
    statusLabels: ADMIN_MENTORING_STATUS_LABELS,
    statusOptions: ADMIN_MENTORING_STATUS_OPTIONS,
    courseOptions: ADMIN_MENTORING_COURSE_OPTIONS,
    periodOptions: ADMIN_MENTORING_PERIOD_OPTIONS,
    sortOptions: ADMIN_MENTORING_SORT_OPTIONS,
    departments,
    departmentSkills,
    teams,
    people,
    mentorMemberships,
    assignments,
    loadTypes,
    loadingBase,
    loadingContext,
    loadingAssignments,
    loading,
    initialized,
    context,
    searchQuery,
    skillFilter,
    mentorFilter,
    teamFilter,
    loadTypeFilter,
    statusFilter,
    sortMode,
    notice,
    selectedDepartment,
    departmentOptions,
    skillOptions,
    teamOptions,
    loadTypeOptions,
    assignmentSkillFilterOptions,
    assignmentMentorFilterOptions,
    assignmentTeamFilterOptions,
    assignmentLoadTypeFilterOptions,
    assignmentStatusFilterOptions,
    activeAssignments,
    summary,
    hasActiveFilters,
    filteredAssignments,
    filterResultText,
    showNotice,
    clearNotice,
    resetFilters,
    personById,
    personLabel,
    mentorMembershipLabel,
    skillName,
    teamName,
    membershipById,
    loadTypeName,
    assignmentSkillName,
    mentorNameForAssignment,
    statusVariant,
    formatHours,
    assignmentPeriodLabel,
    reloadLoadTypes,
    loadBaseData,
    loadDepartmentContext,
    refreshAssignments,
    reloadAll,
  }
}
