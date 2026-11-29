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

describe('employee attempt API contract', () => {
  it('uses public attemptsRemaining instead of raw attempts API', () => {
    const articleView =
      source('views/articles/ArticleDetailsView.vue')

    expect(articleView)
      .toContain(
        'assessment.attemptsRemaining'
      )

    expect(articleView)
      .not.toContain(
        'assessmentAttemptsApi'
      )
  })

  it('starts only by assignment and submits only an owned attempt', () => {
    const lifecycle =
      source('composables/assessments/useAssessmentAttemptLifecycle.js')

    const assessmentView =
      source('views/assessments/AssessmentView.vue')

    expect(assessmentView)
      .toContain(
        'useAssessmentAttemptLifecycle'
      )

    expect(lifecycle)
      .toContain(
        '.startAttempt('
      )

    expect(lifecycle)
      .toContain(
        '.submitAttempt('
      )

    expect(lifecycle)
      .not.toContain(
        '.getAssessment('
      )
  })

  it('delegates attempt draft persistence to the shared composable', () => {
    const assessmentView =
      source('views/assessments/AssessmentView.vue')

    const attemptDraft =
      source('composables/assessments/useAttemptDraft.js')

    expect(assessmentView)
      .toContain(
        'useAttemptDraft'
      )

    expect(assessmentView)
      .not.toContain(
        'saveAssessmentAttemptDraft'
      )

    expect(assessmentView)
      .not.toContain(
        'readAssessmentAttemptDraft'
      )

    expect(attemptDraft)
      .toContain(
        'saveAssessmentAttemptDraft'
      )

    expect(attemptDraft)
      .toContain(
        "'pagehide'"
      )
  })

})
