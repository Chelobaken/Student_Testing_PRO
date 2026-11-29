// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

function source(...segments) {
  return readFileSync(
    resolve(process.cwd(), 'src', ...segments),
    'utf8'
  )
}

const employeeWorkingPages = [
  source('views', 'skills', 'SkillsView.vue'),
  source('views', 'skills', 'SkillDetailsView.vue'),
  source('views', 'articles', 'SkillArticlesView.vue'),
  source('views', 'articles', 'ArticleDetailsView.vue'),
  source('views', 'assessments', 'AssessmentView.vue'),
  source('views', 'results', 'ResultsView.vue'),
]

const resultAttemptCard = source(
  'components',
  'results',
  'ResultAttemptCard.vue'
)

const employeeMatchingQuestion = source(
  'components',
  'assessments',
  'EmployeeMatchingQuestion.vue'
)

const uiSelect = source(
  'components',
  'ui',
  'UiSelect.vue'
)

const foundationSource = source(
  'theme',
  'foundation.css'
)

describe('employee working page responsive layout', () => {
  it('does not preserve wide legacy tables in the employee learning flow', () => {
    for (const page of employeeWorkingPages) {
      expect(page).not.toContain('UiTable')
    }

    expect(resultAttemptCard).not.toContain('UiTable')
  })

  it('uses the current st design tokens instead of legacy aliases', () => {
    const legacyTokens = [
      'var(--text)',
      'var(--text-secondary)',
      'var(--surface)',
      'var(--surface-secondary)',
      'var(--border)',
    ]

    for (const page of [
      ...employeeWorkingPages,
      resultAttemptCard,
    ]) {
      for (const token of legacyTokens) {
        expect(page).not.toContain(token)
      }
    }
  })

  it('uses responsive card/list layouts for skills, articles and results', () => {
    expect(employeeWorkingPages[0]).toContain('skills-grid')
    expect(employeeWorkingPages[2]).toContain('articles-grid')
    expect(employeeWorkingPages[3]).toContain('article-assessments')
    expect(resultAttemptCard).toContain('result-answer-list')
    expect(resultAttemptCard).toContain('@media (max-width: 720px)')
  })

  it('keeps assessment matching controls touch-safe through the shared UI kit', () => {
    const assessmentView = employeeWorkingPages[4]

    expect(assessmentView).toContain('EmployeeMatchingQuestion')
    expect(assessmentView).toContain('UiTag')
    expect(employeeMatchingQuestion).toContain('UiSelect')
    expect(uiSelect).toContain('class="st-ui-control"')
    expect(foundationSource).toContain('.st-ui-control.p-select')
    expect(foundationSource).toContain('.p-select-option')
    expect(foundationSource).toContain('min-height: 44px')
  })
})
