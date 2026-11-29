import {
  describe,
  expect,
  it,
} from 'vitest'

import {
  courseVersionDescription,
  courseVersionLabel,
  hidesAllArticles,
  isArticleAssignmentActive,
  employeeArticleSource,
} from '@/utils/courseVersionAccess'

const now = Date.parse('2026-10-11T12:00:00Z')

function articleAssignment(overrides = {}) {
  return {
    id: 1,
    mentoringAssignmentId: 10,
    courseArticleId: 5,
    status: 1,
    availableFromUtc: null,
    closedAtUtc: null,
    ...overrides,
  }
}

describe('course version access (PublicLearningRestController rules)', () => {
  it('explicit article assignments win over the course version', () => {
    const source = employeeArticleSource({
      courseVersionId: 3,
      articleAssignments: [articleAssignment()],
      versionArticleCount: 0,
      now,
    })

    expect(source).toEqual({ kind: 'assigned', count: 1 })
    expect(hidesAllArticles(source)).toBe(false)
  })

  it('an empty issued version hides all articles', () => {
    const source = employeeArticleSource({ courseVersionId: 3, versionArticleCount: 0, now })

    expect(source).toEqual({ kind: 'version', count: 0 })
    expect(hidesAllArticles(source)).toBe(true)
  })

  it('does not flag versions with articles or with an unknown count', () => {
    expect(hidesAllArticles(employeeArticleSource({ courseVersionId: 3, versionArticleCount: 4, now }))).toBe(false)
    expect(hidesAllArticles(employeeArticleSource({ courseVersionId: 3, versionArticleCount: null, now }))).toBe(false)
  })

  it('without a version employees see the skill articles', () => {
    expect(employeeArticleSource({ courseVersionId: null, now })).toEqual({ kind: 'skill' })
  })

  it('ignores inactive, closed and not yet started article assignments', () => {
    const ignored = [
      articleAssignment({ status: 2 }),
      articleAssignment({ closedAtUtc: '2026-10-01T00:00:00Z' }),
      articleAssignment({ availableFromUtc: '2026-12-01T00:00:00Z' }),
    ]

    ignored.forEach((item) => expect(isArticleAssignmentActive(item, now)).toBe(false))
    expect(employeeArticleSource({ courseVersionId: 3, articleAssignments: ignored, versionArticleCount: 0, now }))
      .toEqual({ kind: 'version', count: 0 })
    expect(isArticleAssignmentActive(
      articleAssignment({ availableFromUtc: '2026-10-01T00:00:00Z', closedAtUtc: '2026-12-01T00:00:00Z' }),
      now
    )).toBe(true)
  })

  it('labels versions with the template name and publication status', () => {
    const version = { versionNumber: 2, title: 'Осень 2026', published: true }

    expect(courseVersionLabel(version, 'Java')).toBe('Java · v2')
    expect(courseVersionLabel(version)).toBe('v2')
    expect(courseVersionDescription(version)).toBe('Осень 2026 · опубликована')
    expect(courseVersionDescription({ ...version, published: false })).toBe('Осень 2026 · черновик')
  })
})
