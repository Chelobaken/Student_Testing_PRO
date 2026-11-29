import {
  computed,
  ref,
} from 'vue'

import {
  getApiErrorMessage,
  skillsApi,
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
]

/**
 * Owns the read-only skills workspace state: loading, notice,
 * local filters/sorting and stale-refresh protection.
 * Skill validation/create/update/delete deliberately stay in SkillsAdminView.
 */
export function useAdminSkillsData() {
  const skills = ref([])
  const loading = ref(false)

  const notice = ref({
    type: 'info',
    message: '',
  })

  const searchQuery = ref('')
  const descriptionFilter = ref('all')
  const sortMode = ref('name-asc')

  const skillsRequest = createLatestRequestGuard()

  const hasActiveFilters = computed(() => {
    return Boolean(searchQuery.value.trim()) ||
      descriptionFilter.value !== 'all' ||
      sortMode.value !== 'name-asc'
  })

  const filteredSkills = computed(() => {
    const query = searchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')

    const result = skills.value.filter((skill) => {
      const description = String(
        skill.description ?? ''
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
        skill.name,
        skill.description,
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

      return String(left.name ?? '').localeCompare(
        String(right.name ?? ''),
        'ru'
      )
    })
  })

  const filterResultText = computed(() => {
    return `Показано: ${filteredSkills.value.length} из ${skills.value.length}`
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

  async function loadSkills() {
    const requestId = skillsRequest.begin()
    loading.value = true

    try {
      const response = await skillsApi.getAll()
      const nextSkills = listFromResponse(response)

      if (!skillsRequest.isCurrent(requestId)) {
        return false
      }

      skills.value = nextSkills
      return true
    } catch (error) {
      if (!skillsRequest.isCurrent(requestId)) {
        return false
      }

      showNotice(
        'error',
        getApiErrorMessage(
          error,
          'Не удалось загрузить навыки'
        )
      )
      return false
    } finally {
      if (skillsRequest.isCurrent(requestId)) {
        loading.value = false
      }
    }
  }

  return {
    descriptionOptions: DESCRIPTION_OPTIONS,
    sortOptions: SORT_OPTIONS,
    skills,
    loading,
    notice,
    searchQuery,
    descriptionFilter,
    sortMode,
    hasActiveFilters,
    filteredSkills,
    filterResultText,
    showNotice,
    clearNotice,
    resetFilters,
    loadSkills,
  }
}
