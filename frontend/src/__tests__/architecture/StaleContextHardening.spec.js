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

describe('stale context hardening', () => {
  it.each([
    [
      'skill articles',
      'views/articles/SkillArticlesView.vue',
      'articlesRequest',
      'requestedSkillId',
    ],
    [
      'article details',
      'views/articles/ArticleDetailsView.vue',
      'articleRequest',
      'requestedArticleId',
    ],
    [
      'skill details',
      'views/skills/SkillDetailsView.vue',
      'skillRequest',
      'requestedSkillId',
    ],
  ])(
    'guards %s loader commits with the latest request token',
    (
      _name,
      relativePath,
      guardName,
      capturedContext
    ) => {
      const view = source(relativePath)

      expect(view)
        .toContain('createAbortableRequestGuard')

      expect(view)
        .toContain(`${guardName}.begin()`)

      expect(view)
        .toContain(`${guardName}.isCurrent(`)

      expect(view)
        .toContain('{ signal }')

      expect(view)
        .toContain(`${guardName}.invalidate()`)

      expect(view)
        .toContain(capturedContext)
    }
  )

  it('reloads skill details when the active workspace mode changes', () => {
    const view = source('views/skills/SkillDetailsView.vue')

    expect(view)
      .toContain('requestedEmployeeMode')

    expect(view)
      .toContain('() => authStore.isEmployeeMode')
  })

  it('guards department skill loading and captures mutation department context', () => {
    const view = source('views/admin/DepartmentSkillsView.vue')
    const dataSource = source('composables/admin/department-skills/useAdminDepartmentSkillsData.js')

    expect(dataSource)
      .toContain('assignedSkillsRequest.begin()')

    expect(dataSource)
      .toContain('assignedSkillsRequest.isCurrent(')

    expect(dataSource)
      .toContain('requestedDepartmentId')

    expect(view.match(/const targetDepartmentId/g))
      .toHaveLength(2)

    expect(view)
      .toContain('departmentsApi.addSkill(\n            targetDepartmentId,')

    expect(view)
      .toContain('departmentsApi.removeSkill(\n            targetDepartmentId,')

    expect(view)
      .toContain(':disabled="loading || saving"')
  })

  it('builds read-only mentor workload off a captured period and commits it atomically', () => {
    const loader = source('composables/mentor/useMentorWorkloadData.js')

    expect(loader)
      .toContain('createAbortableRequestGuard')

    expect(loader)
      .toContain('assignmentsRequest.begin()')

    expect(loader)
      .toContain('assignmentsRequest.isCurrent(')

    expect(loader)
      .toContain('const periodContext = {')

    expect(loader)
      .toContain('const membershipSnapshot =')

    expect(loader)
      .toContain('const rawAssignments = responses')

    expect(loader)
      .toContain('getSharedLearningContextCache')

    expect(loader)
      .toContain('`team:${teamId}`')

    expect(loader)
      .toContain('teamsApi.getById(\n                    teamId\n                  )')

    expect(loader)
      .not.toContain('teamsApi.getById(teamId, { signal })')
  })

  it('keeps mentor workload free from mutation requests', () => {
    const view = source('views/mentor/MentorWorkloadView.vue')

    expect(view)
      .not.toContain('createAssignment(')

    expect(view)
      .not.toContain('updateAssignment(')

    expect(view)
      .not.toContain('createArticleAssignment(')

    expect(view)
      .not.toContain('updateArticleAssignmentStatus(')
  })
})
