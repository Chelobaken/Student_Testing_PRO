import {
  describe,
  expect,
  it,
} from 'vitest'

import componentSource from '@/views/admin/MentoringAssignmentsView.vue?raw'
import mutationSource from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentMutations.js?raw'

import {
  isAssignableMentorMembership,
} from '@/utils/mentorMembershipEligibility'

describe('admin workload membership eligibility', () => {
  it('allows only active non-removed mentor memberships for new workload', () => {
    expect(
      isAssignableMentorMembership({
        id: 10,
        role: 1,
        status: 1,
        removedAtUtc: null,
      })
    ).toBe(true)

    expect(
      isAssignableMentorMembership({
        id: 11,
        role: 1,
        status: 2,
        removedAtUtc: null,
      })
    ).toBe(false)

    expect(
      isAssignableMentorMembership({
        id: 12,
        role: 1,
        status: 1,
        removedAtUtc: '2026-09-20T10:00:00Z',
      })
    ).toBe(false)

    expect(
      isAssignableMentorMembership({
        id: 13,
        role: 2,
        status: 1,
        removedAtUtc: null,
      })
    ).toBe(false)
  })

  it('rechecks the selected membership immediately before creating active workload', () => {
    expect(componentSource).toContain('useAdminMentoringAssignmentMutations')
    expect(mutationSource).toContain('currentAssignableMembershipIds(')
    expect(mutationSource).toContain('revalidateAssignableMentorMembershipIds')
    expect(mutationSource).toContain('formSnapshot.skillMembershipId')
    expect(mutationSource).toContain('const formSnapshot = captureAssignmentForm()')
    expect(mutationSource).toContain('Выбранное назначение наставника больше не активно')
  })
})
