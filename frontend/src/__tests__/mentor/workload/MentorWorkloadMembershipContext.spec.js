import {
  readFileSync,
} from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

function source(relativePath) {
  return readFileSync(
    resolve(process.cwd(), 'src', relativePath),
    'utf8'
  )
}

describe('mentor workload membership context', () => {
  it('keeps duplicate skill memberships separate in the read-only workload view', () => {
    const workload = source('views/mentor/MentorWorkloadView.vue')
    const loader = source('composables/mentor/useMentorWorkloadData.js')
    const presentation = source('composables/mentor/useMentorWorkloadPresentation.js')

    expect(loader).toContain('const membershipSnapshot =')
    expect(loader).toMatch(/skillMembershipId:\s*membership\.id/)
    expect(presentation).toContain('const groupedAssignments = computed(')
    expect(presentation).toContain('assignment.skillMembershipId')

    expect(workload)
      .toContain(':key="team.skillMembershipId"')

    expect(presentation).not.toContain('membershipBySkillId')
  })

  it('does not expose workload mutation controls to mentors', () => {
    const workload = source('views/mentor/MentorWorkloadView.vue')
    const loader = source('composables/mentor/useMentorWorkloadData.js')

    expect(loader).toContain('mentoringApi.getAssignments')

    expect(workload)
      .toContain('Нагрузка назначается администратором')
    expect(workload)
      .toContain('Здесь доступен просмотр и фильтрация')

    expect(workload)
      .not.toContain('createArticleAssignment')

    expect(workload)
      .not.toContain('updateArticleAssignmentStatus')

    expect(workload)
      .not.toContain('assignArticles')

    expect(workload)
      .not.toContain('UiCheckbox')
    expect(loader).not.toMatch(/mentoringApi\.(?:create|update|delete|remove)/)
  })
})
