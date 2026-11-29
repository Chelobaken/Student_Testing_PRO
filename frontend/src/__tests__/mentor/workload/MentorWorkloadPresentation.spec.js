import { ref } from 'vue'
import { describe, expect, it } from 'vitest'
import { useMentorWorkloadPresentation } from '@/composables/mentor/useMentorWorkloadPresentation'

function setup() {
  const assignments = ref([
    { id: 1, skillMembershipId: 11, teamId: 20, teamName: 'КБ-23', loadTypeId: 3, status: 1, hoursPerWeek: 2.5, notes: 'Основной поток' },
    { id: 2, skillMembershipId: 12, teamId: 21, teamName: 'КБ-24', loadTypeId: 4, status: 2, hoursPerWeek: 1, notes: 'Дополнительный поток' },
  ])
  const state = useMentorWorkloadPresentation({
    skillMemberships: ref([
      { id: 11, skillId: 7 },
      { id: 12, skillId: 7 },
    ]),
    skills: ref([{ id: 7, name: 'Алгоритмы' }]),
    assignments,
    loadTypes: ref([{ id: 3, name: 'Статьи' }, { id: 4, name: 'Практики' }]),
    level: ref(1),
    period: ref(1),
    planYear: ref(2026),
  })
  return { ...state, assignments }
}

describe('useMentorWorkloadPresentation', () => {
  it('keeps different membership ids separate even for the same skill', () => {
    const workload = setup()
    expect(workload.groupedAssignments.value).toHaveLength(2)
    expect(workload.groupedAssignments.value.map((team) => team.skillMembershipId)).toEqual([11, 12])
    expect(workload.skillFilterOptions.value).toEqual([
      { value: 'all', label: 'Все навыки' },
      { value: '7', label: 'Алгоритмы' },
    ])
    expect(workload.skillCount.value).toBe(1)
    expect(workload.teamCount.value).toBe(2)
    expect(workload.totalHoursPerWeek.value).toBe(3.5)
  })

  it('filters by skill, team, load type, status and text without changing the source', () => {
    const workload = setup()
    workload.skillFilter.value = '7'
    workload.teamFilter.value = '21'
    workload.loadTypeFilter.value = '4'
    workload.statusFilter.value = '2'
    workload.searchQuery.value = 'ДОПОЛНИТЕЛЬНЫЙ'

    expect(workload.filteredAssignments.value.map((item) => item.id)).toEqual([2])
    expect(workload.groupedAssignments.value.map((team) => team.skillMembershipId)).toEqual([12])
    expect(workload.workloadResultText.value).toBe('Показано: 1 из 2')
    expect(workload.hasActiveWorkspaceFilters.value).toBe(true)
    expect(workload.assignments.value).toHaveLength(2)

    workload.resetWorkspaceFilters()
    expect(workload.filteredAssignments.value).toHaveLength(2)
    expect(workload.hasActiveWorkspaceFilters.value).toBe(false)
    expect(workload.workloadResultText.value).toBe('Записей нагрузки: 2')
  })

  it('formats display labels and gives non-numeric hours a safe fallback', () => {
    const workload = setup()
    expect(workload.periodLabel.value).toContain('2026')
    expect(workload.teamFilterOptions.value.map((item) => item.label)).toContain('КБ-23')
    expect(workload.statusLabel(1)).toBe('Активно')
    expect(workload.statusClass(4)).toContain('mentor-status--danger')
    expect(workload.formatHours(Number.NaN)).toBe('0')
  })
})
