// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

const source = (relativePath) => readFileSync(resolve(process.cwd(), 'src', relativePath), 'utf8')
const workload = source('views/mentor/MentorWorkloadView.vue')
const presentation = source('composables/mentor/useMentorWorkloadPresentation.js')
const loader = source('composables/mentor/useMentorWorkloadData.js')

describe('mentor workload read-only workspace', () => {
  it('connects the read-only loader and presentation state without moving UI into composables', () => {
    expect(workload).toContain('useMentorWorkloadData({')
    expect(workload).toContain('useMentorWorkloadPresentation({')
    expect(workload).toContain('onBeforeUnmount(workload.dispose)')
    expect(workload).not.toContain('mentoringApi.getAssignments')
    expect(loader).not.toMatch(/mentoringApi\.(?:create|update|delete|remove)/)
  })

  it('adds client-side workspace filters without changing assignment loading', () => {
    expect(workload).toContain('UiFilterBar')
    expect(presentation).toContain("const searchQuery = ref('')")
    expect(presentation).toContain("const skillFilter = ref('all')")
    expect(presentation).toContain("const teamFilter = ref('all')")
    expect(presentation).toContain("const loadTypeFilter = ref('all')")
    expect(presentation).toContain("const statusFilter = ref('all')")
    expect(presentation).toContain('const filteredAssignments = computed(')
    expect(workload).toContain('search-placeholder="Навык, команда, тип нагрузки или примечание"')
    expect(loader).toContain('mentoringApi.getAssignments')
  })

  it('teams only visible assignments while keeping membership context', () => {
    expect(presentation).toContain('filteredAssignments.value.forEach(')
    expect(presentation).toContain('assignment.skillMembershipId')
    expect(workload).toContain(':key="team.skillMembershipId"')
    expect(workload).toContain('skillMembershipId:\n        team.skillMembershipId')
  })

  it('keeps workload mutation unavailable in the mentor UI', () => {
    expect(workload).toContain('Нагрузка назначается администратором')
    expect(workload).toContain('Здесь доступен просмотр и фильтрация')
    expect(workload).not.toContain('createAssignment')
    expect(workload).not.toContain('updateAssignment')
    expect(workload).not.toContain('createArticleAssignment')
    expect(workload).not.toContain('updateArticleAssignmentStatus')
    expect(workload).not.toContain('UiDrawer')
    expect(workload).not.toContain('useOverlayForm')
  })

  it('provides a recoverable empty state for over-filtered data', () => {
    expect(workload).toContain('!filteredAssignments.length')
    expect(workload).toContain('По текущему поиску и фильтрам записи нагрузки не найдены.')
    expect(workload).toContain('@click="resetWorkspaceFilters"')
  })
})
