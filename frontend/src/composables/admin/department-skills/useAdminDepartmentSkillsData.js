import {
  computed,
  ref,
} from 'vue'

import {
  departmentsApi,
  getApiErrorMessage,
  skillsApi,
} from '@/api'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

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
 * Owns read-side state for the admin department/skill workspace.
 * Department-skill mutations deliberately remain in DepartmentSkillsView.
 */
export function useAdminDepartmentSkillsData() {
  const departments = ref([])
  const skills = ref([])
  const assignedSkills = ref([])

  const departmentId = ref('')
  const searchQuery = ref('')
  const sortMode = ref('name-asc')

  const loadingBase = ref(false)
  const loadingAssigned = ref(false)

  const notice = ref({
    type: 'info',
    message: '',
  })

  const baseRequest = createLatestRequestGuard()
  const assignedSkillsRequest =
    createLatestRequestGuard()

  const loading = computed(() => {
    return (
      loadingBase.value ||
      loadingAssigned.value
    )
  })

  const departmentOptions = computed(() => {
    return departments.value
      .map((department) => ({
        value: String(department.id),
        label: department.code
          ? `${department.name} (${department.code})`
          : department.name,
      }))
      .sort((left, right) =>
        left.label.localeCompare(right.label, 'ru')
      )
  })

  const selectedDepartment = computed(() => {
    return departments.value.find(
      (item) =>
        Number(item.id) ===
        Number(departmentId.value)
    ) ?? null
  })

  const assignedIds = computed(() => {
    return new Set(
      assignedSkills.value.map(
        (item) => Number(item.id)
      )
    )
  })

  const availableSkills = computed(() => {
    return skills.value.filter(
      (skill) =>
        !assignedIds.value.has(
          Number(skill.id)
        )
    )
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

  function showNotice(type, message) {
    notice.value = {
      type,
      message,
    }
  }

  function clearNotice() {
    notice.value.message = ''
  }

  async function loadBaseData() {
    const requestId = baseRequest.begin()
    loadingBase.value = true

    try {
      const [
        departmentsResponse,
        skillsResponse,
      ] = await Promise.all([
        departmentsApi.getAll(),
        skillsApi.getAll(),
      ])

      if (!baseRequest.isCurrent(requestId)) {
        return false
      }

      departments.value = listFromResponse(
        departmentsResponse
      ).sort((left, right) =>
        String(left?.name ?? '').localeCompare(
          String(right?.name ?? ''),
          'ru'
        )
      )

      skills.value = listFromResponse(
        skillsResponse
      ).sort((left, right) =>
        String(left?.name ?? '').localeCompare(
          String(right?.name ?? ''),
          'ru'
        )
      )

      if (
        !departmentId.value &&
        departments.value.length
      ) {
        departmentId.value = String(
          departments.value[0].id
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
          'Не удалось загрузить департаменты и навыки.'
        )
      )

      return false
    } finally {
      if (baseRequest.isCurrent(requestId)) {
        loadingBase.value = false
      }
    }
  }

  async function loadAssignedSkills() {
    const requestId =
      assignedSkillsRequest.begin()

    const requestedDepartmentId =
      Number(departmentId.value)

    if (
      !Number.isInteger(requestedDepartmentId) ||
      requestedDepartmentId <= 0
    ) {
      assignedSkills.value = []
      loadingAssigned.value = false
      return false
    }

    loadingAssigned.value = true

    try {
      const response =
        await departmentsApi.getSkills(
          requestedDepartmentId
        )

      if (
        !assignedSkillsRequest.isCurrent(
          requestId
        )
      ) {
        return false
      }

      assignedSkills.value =
        listFromResponse(response)

      return true
    } catch (error) {
      if (
        !assignedSkillsRequest.isCurrent(
          requestId
        )
      ) {
        return false
      }

      assignedSkills.value = []

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить навыки департамента.'
        )
      )

      return false
    } finally {
      if (
        assignedSkillsRequest.isCurrent(
          requestId
        )
      ) {
        loadingAssigned.value = false
      }
    }
  }

  return {
    sortOptions: SORT_OPTIONS,
    departments,
    skills,
    assignedSkills,
    departmentId,
    searchQuery,
    sortMode,
    loadingBase,
    loadingAssigned,
    loading,
    notice,
    departmentOptions,
    selectedDepartment,
    availableSkills,
    hasActiveFilters,
    filteredAssignedSkills,
    filteredAvailableSkills,
    filterResultText,
    resetFilters,
    showNotice,
    clearNotice,
    loadBaseData,
    loadAssignedSkills,
  }
}
