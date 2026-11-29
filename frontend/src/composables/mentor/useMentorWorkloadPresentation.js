import { computed, ref } from 'vue'

/**
 * Read-only presentation state for the mentor workload. The view and the
 * network loader share the same refs; no assignment is mutated or refetched
 * when the user changes the client-side filters.
 */
export function useMentorWorkloadPresentation({
  skillMemberships,
  skills,
  assignments,
  loadTypes,
  level,
  period,
  planYear,
}) {
  const searchQuery = ref('')
  const skillFilter = ref('all')
  const teamFilter = ref('all')
  const loadTypeFilter = ref('all')
  const statusFilter = ref('all')

  const membershipById = computed(() => {
    return new Map(
      skillMemberships.value.map(
        (item) => [
          Number(item.id),
          item,
        ]
      )
    )
  })

  const skillById = computed(() => {
    return new Map(
      skills.value.map(
        (item) => [
          Number(item.id),
          item,
        ]
      )
    )
  })

  const loadTypeById = computed(() => {
    return new Map(
      loadTypes.value.map(
        (item) => [
          Number(item.id),
          item,
        ]
      )
    )
  })

  const skillFilterOptions = computed(() => {
    const ids = [
      ...new Set(
        assignments.value
          .map((assignment) => {
            const membership =
              membershipById.value.get(
                Number(
                  assignment.skillMembershipId
                )
              )

            return Number(
              membership?.skillId
            )
          })
          .filter(Boolean)
      ),
    ]

    return [
      { value: 'all', label: 'Все навыки' },
      ...ids
        .map((skillId) => ({
          value: String(skillId),
          label: skillName(skillId),
        }))
        .sort((left, right) =>
          left.label.localeCompare(
            right.label,
            'ru'
          )
        ),
    ]
  })

  const teamFilterOptions = computed(() => {
    const teams = new Map()

    assignments.value.forEach(
      (assignment) => {
        const id = Number(
          assignment.teamId
        )

        if (!id || teams.has(id)) {
          return
        }

        teams.set(
          id,
          teamName(assignment)
        )
      }
    )

    return [
      { value: 'all', label: 'Все команды' },
      ...[...teams.entries()]
        .map(([id, label]) => ({
          value: String(id),
          label,
        }))
        .sort((left, right) =>
          left.label.localeCompare(
            right.label,
            'ru'
          )
        ),
    ]
  })

  const loadTypeFilterOptions = computed(() => {
    const ids = [
      ...new Set(
        assignments.value
          .map((assignment) =>
            Number(
              assignment.loadTypeId
            )
          )
          .filter(Boolean)
      ),
    ]

    return [
      { value: 'all', label: 'Все типы' },
      ...ids
        .map((loadTypeId) => ({
          value: String(loadTypeId),
          label: loadTypeName(
            loadTypeId
          ),
        }))
        .sort((left, right) =>
          left.label.localeCompare(
            right.label,
            'ru'
          )
        ),
    ]
  })

  const statusFilterOptions = computed(() => {
    const statuses = [
      ...new Set(
        assignments.value
          .map((assignment) =>
            Number(assignment.status)
          )
          .filter((value) =>
            Number.isFinite(value)
          )
      ),
    ]

    return [
      { value: 'all', label: 'Все статусы' },
      ...statuses.map((status) => ({
        value: String(status),
        label: statusLabel(status),
      })),
    ]
  })

  const hasActiveWorkspaceFilters = computed(() => {
    return (
      Boolean(
        searchQuery.value.trim()
      ) ||
      skillFilter.value !== 'all' ||
      teamFilter.value !== 'all' ||
      loadTypeFilter.value !== 'all' ||
      statusFilter.value !== 'all'
    )
  })

  const filteredAssignments = computed(() => {
    const query =
      searchQuery.value
        .trim()
        .toLocaleLowerCase('ru')

    return assignments.value.filter(
      (assignment) => {
        const membership =
          membershipById.value.get(
            Number(
              assignment.skillMembershipId
            )
          )

        const skillId = Number(
          membership?.skillId
        )

        if (
          skillFilter.value !== 'all' &&
          String(skillId) !==
            skillFilter.value
        ) {
          return false
        }

        if (
          teamFilter.value !== 'all' &&
          String(
            assignment.teamId
          ) !== teamFilter.value
        ) {
          return false
        }

        if (
          loadTypeFilter.value !== 'all' &&
          String(
            assignment.loadTypeId
          ) !== loadTypeFilter.value
        ) {
          return false
        }

        if (
          statusFilter.value !== 'all' &&
          String(
            assignment.status
          ) !== statusFilter.value
        ) {
          return false
        }

        if (!query) {
          return true
        }

        const searchable = [
          skillName(skillId),
          teamName(assignment),
          loadTypeName(
            assignment.loadTypeId
          ),
          statusLabel(
            assignment.status
          ),
          assignment.notes,
          assignment.courseVersionId
            ? `версия курса ${assignment.courseVersionId}`
            : '',
        ]
          .filter(Boolean)
          .join(' ')
          .toLocaleLowerCase('ru')

        return searchable.includes(query)
      }
    )
  })

  const workloadResultText = computed(() => {
    if (
      filteredAssignments.value.length ===
      assignments.value.length
    ) {
      return `Записей нагрузки: ${assignments.value.length}`
    }

    return (
      `Показано: ${filteredAssignments.value.length} ` +
      `из ${assignments.value.length}`
    )
  })

  const periodLabel = computed(() => {
    return (
      `${level.value} курс, ` +
      `${period.value} период, ` +
      `${planYear.value}`
    )
  })

  const skillCount = computed(() => {
    return new Set(
      filteredAssignments.value
        .map((item) => {
          const membership =
            membershipById.value.get(
              Number(
                item.skillMembershipId
              )
            )

          return Number(
            membership?.skillId
          )
        })
        .filter(Boolean)
    ).size
  })

  const teamCount = computed(() => {
    return new Set(
      filteredAssignments.value
        .map((item) => Number(item.teamId))
        .filter(Boolean)
    ).size
  })

  const totalHoursPerWeek = computed(() => {
    return filteredAssignments.value.reduce(
      (sum, item) =>
        sum + Number(item.hoursPerWeek ?? 0),
      0
    )
  })

  const groupedAssignments = computed(() => {
    const teams = new Map()

    filteredAssignments.value.forEach(
      (assignment) => {
        const membershipId = Number(
          assignment.skillMembershipId
        )

        if (!membershipId) {
          return
        }

        if (!teams.has(membershipId)) {
          teams.set(membershipId, [])
        }

        teams.get(membershipId).push(
          assignment
        )
      }
    )

    return [...teams.entries()]
      .map(([skillMembershipId, items]) => {
        const membership =
          membershipById.value.get(
            Number(skillMembershipId)
          )

        const skillId = Number(
          membership?.skillId
        )

        return {
          skillMembershipId,
          skillId,
          skillName:
            skillName(skillId),
          items: [...items].sort(
            (left, right) =>
              teamName(left).localeCompare(
                teamName(right),
                'ru'
              ) ||
              loadTypeName(left.loadTypeId)
                .localeCompare(
                  loadTypeName(
                    right.loadTypeId
                  ),
                  'ru'
                )
          ),
        }
      })
      .sort(
        (left, right) =>
          left.skillName.localeCompare(
            right.skillName,
            'ru'
          )
      )
  })

  function skillName(skillId) {
    if (!skillId) {
      return 'Навык не определён'
    }

    return (
      skillById.value.get(
        Number(skillId)
      )?.name ??
      'Навык без названия'
    )
  }

  function teamName(assignment) {
    return (
      assignment.teamName ||
      assignment.teamCode ||
      'Команда без названия'
    )
  }

  function loadTypeName(loadTypeId) {
    return (
      loadTypeById.value.get(
        Number(loadTypeId)
      )?.name ??
      'Неизвестный тип нагрузки'
    )
  }

  function statusLabel(status) {
    switch (Number(status)) {
      case 1:
        return 'Активно'
      case 2:
        return 'Черновик'
      case 3:
        return 'Закрыто'
      case 4:
        return 'Приостановлено'
      default:
        return 'Неизвестный статус'
    }
  }

  function statusClass(status) {
    switch (Number(status)) {
      case 1:
        return 'mentor-status mentor-status--success'
      case 2:
        return 'mentor-status mentor-status--warning'
      case 3:
        return 'mentor-status'
      case 4:
        return 'mentor-status mentor-status--danger'
      default:
        return 'mentor-status'
    }
  }

  function formatHours(value) {
    const numeric = Number(value ?? 0)

    if (!Number.isFinite(numeric)) {
      return '0'
    }

    return numeric.toLocaleString('ru-RU', {
      maximumFractionDigits: 2,
    })
  }

  function resetWorkspaceFilters() {
    searchQuery.value = ''
    skillFilter.value = 'all'
    teamFilter.value = 'all'
    loadTypeFilter.value = 'all'
    statusFilter.value = 'all'
  }
  return {
    searchQuery,
    skillFilter,
    teamFilter,
    loadTypeFilter,
    statusFilter,
    skillFilterOptions,
    teamFilterOptions,
    loadTypeFilterOptions,
    statusFilterOptions,
    hasActiveWorkspaceFilters,
    filteredAssignments,
    workloadResultText,
    periodLabel,
    skillCount,
    teamCount,
    totalHoursPerWeek,
    groupedAssignments,
    skillName,
    teamName,
    loadTypeName,
    statusLabel,
    statusClass,
    formatHours,
    resetWorkspaceFilters,
  }
}
