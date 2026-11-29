import {
  computed,
  ref,
} from 'vue'

import {
  departmentsApi,
  getApiErrorMessage,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

const DESCRIPTION_OPTIONS = [
  { value: 'all', label: 'Все' },
  { value: 'with-description', label: 'С описанием' },
  { value: 'without-description', label: 'Без описания' },
]

const SORT_OPTIONS = [
  { value: 'name-asc', label: 'Название А–Я' },
  { value: 'name-desc', label: 'Название Я–А' },
  { value: 'code-asc', label: 'Код А–Я' },
]

/**
 * Owns the read-only departments workspace state: loading, notice,
 * local filters/sorting and stale-refresh protection.
 * Department create/update/delete deliberately stay in DepartmentsView.
 */
export function useAdminDepartmentsData() {
  const departments = ref([])
  const loading = ref(false)

  const notice = ref({
    type: 'info',
    message: '',
  })

  const searchQuery = ref('')
  const descriptionFilter = ref('all')
  const sortMode = ref('name-asc')

  const departmentsRequest = createLatestRequestGuard()

  const hasActiveFilters = computed(() => {
    return Boolean(searchQuery.value.trim()) ||
      descriptionFilter.value !== 'all' ||
      sortMode.value !== 'name-asc'
  })

  const filteredDepartments = computed(() => {
    const query = searchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')

    const result = departments.value.filter((department) => {
      const description = String(
        department.description ?? ''
      ).trim()

      if (
        descriptionFilter.value === 'with-description' &&
        !description
      ) {
        return false
      }

      if (
        descriptionFilter.value === 'without-description' &&
        description
      ) {
        return false
      }

      if (!query) {
        return true
      }

      const haystack = [
        department.name,
        department.code,
        department.description,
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

      return String(left.name ?? '').localeCompare(
        String(right.name ?? ''),
        'ru'
      )
    })
  })

  const filterResultText = computed(() => {
    return `Показано: ${filteredDepartments.value.length} из ${departments.value.length}`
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

  function resetFilters() {
    searchQuery.value = ''
    descriptionFilter.value = 'all'
    sortMode.value = 'name-asc'
  }

  async function loadDepartments() {
    const requestId = departmentsRequest.begin()
    loading.value = true

    try {
      const response = await departmentsApi.getAll()
      const nextDepartments = listFromResponse(response)

      if (!departmentsRequest.isCurrent(requestId)) {
        return false
      }

      departments.value = nextDepartments
      return true
    } catch (error) {
      if (!departmentsRequest.isCurrent(requestId)) {
        return false
      }

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить департаменты'
        )
      )
      return false
    } finally {
      if (departmentsRequest.isCurrent(requestId)) {
        loading.value = false
      }
    }
  }

  return {
    descriptionOptions: DESCRIPTION_OPTIONS,
    sortOptions: SORT_OPTIONS,
    departments,
    loading,
    notice,
    searchQuery,
    descriptionFilter,
    sortMode,
    hasActiveFilters,
    filteredDepartments,
    filterResultText,
    showNotice,
    clearNotice,
    resetFilters,
    loadDepartments,
  }
}
