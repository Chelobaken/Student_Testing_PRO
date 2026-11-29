import {
  computed,
  ref,
} from 'vue'

import {
  departmentsApi,
  getApiErrorMessage,
  teamsApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

const SORT_OPTIONS = [
  { value: 'name-asc', label: 'Название А–Я' },
  { value: 'name-desc', label: 'Название Я–А' },
  { value: 'code-asc', label: 'Код А–Я' },
  { value: 'department-asc', label: 'Департамент А–Я' },
]

/**
 * Owns the read-only admin teams workspace state: departments, teams,
 * presentation helpers, filters and stale-request protection.
 * Team and membership mutations deliberately stay in TeamsView so their
 * existing CRUD and member-management flows remain explicit.
 */
export function useAdminTeamsData() {
  const departments = ref([])
  const teams = ref([])
  const loading = ref(false)

  const notice = ref({
    type: 'info',
    message: '',
  })

  const searchQuery = ref('')
  const departmentFilter = ref('all')
  const sortMode = ref('name-asc')

  const dataRequest = createLatestRequestGuard()

  function showNotice(type, message) {
    notice.value = {
      type,
      message,
    }
  }

  function clearNotice() {
    notice.value.message = ''
  }

  function departmentName(departmentId) {
    const department = departments.value.find(
      (item) => Number(item.id) === Number(departmentId)
    )

    return department?.name ?? 'Департамент не найден'
  }

  const departmentOptions = computed(() => {
    return departments.value
      .map((department) => ({
        value: String(department.id),
        label: department.name,
      }))
      .sort((left, right) =>
        left.label.localeCompare(right.label, 'ru')
      )
  })

  const departmentFilterOptions = computed(() => [
    { value: 'all', label: 'Все департаменты' },
    ...departmentOptions.value,
  ])

  const hasActiveFilters = computed(() => {
    return Boolean(searchQuery.value.trim()) ||
      departmentFilter.value !== 'all' ||
      sortMode.value !== 'name-asc'
  })

  const filteredTeams = computed(() => {
    const query = searchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')

    const result = teams.value.filter((team) => {
      if (
        departmentFilter.value !== 'all' &&
        String(team.departmentId) !== departmentFilter.value
      ) {
        return false
      }

      if (!query) {
        return true
      }

      const haystack = [
        team.name,
        team.code,
        departmentName(team.departmentId),
      ]
        .filter((value) => value !== null && value !== undefined)
        .join(' ')
        .toLocaleLowerCase('ru-RU')

      return haystack.includes(query)
    })

    return [...result].sort((left, right) => {
      if (sortMode.value === 'name-desc') {
        return String(right.name ?? '').localeCompare(
          String(left.name ?? ''),
          'ru'
        )
      }

      if (sortMode.value === 'code-asc') {
        return String(left.code ?? '').localeCompare(
          String(right.code ?? ''),
          'ru'
        )
      }

      if (sortMode.value === 'department-asc') {
        return departmentName(left.departmentId).localeCompare(
          departmentName(right.departmentId),
          'ru'
        ) || String(left.name ?? '').localeCompare(
          String(right.name ?? ''),
          'ru'
        )
      }

      return String(left.name ?? '').localeCompare(
        String(right.name ?? ''),
        'ru'
      )
    })
  })

  const filterResultText = computed(() => {
    return `Показано: ${filteredTeams.value.length} из ${teams.value.length}`
  })

  function resetFilters() {
    searchQuery.value = ''
    departmentFilter.value = 'all'
    sortMode.value = 'name-asc'
  }

  async function loadData({ clearMessage = false } = {}) {
    const requestId = dataRequest.begin()
    loading.value = true

    if (clearMessage) {
      clearNotice()
    }

    try {
      const [
        departmentsResponse,
        teamsResponse,
      ] = await Promise.all([
        departmentsApi.getAll(),
        teamsApi.getAll(),
      ])

      const nextDepartments = listFromResponse(departmentsResponse)
      const nextTeams = listFromResponse(teamsResponse)

      if (!dataRequest.isCurrent(requestId)) {
        return false
      }

      departments.value = nextDepartments
      teams.value = nextTeams
      return true
    } catch (error) {
      if (!dataRequest.isCurrent(requestId)) {
        return false
      }

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить команды'
        )
      )
      return false
    } finally {
      if (dataRequest.isCurrent(requestId)) {
        loading.value = false
      }
    }
  }

  return {
    sortOptions: SORT_OPTIONS,
    departments,
    teams,
    loading,
    notice,
    searchQuery,
    departmentFilter,
    sortMode,
    departmentOptions,
    departmentFilterOptions,
    hasActiveFilters,
    filteredTeams,
    filterResultText,
    showNotice,
    clearNotice,
    departmentName,
    resetFilters,
    loadData,
  }
}
