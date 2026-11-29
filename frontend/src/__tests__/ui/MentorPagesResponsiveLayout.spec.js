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

const skills = source(
  'views', 'skills', 'SkillsView.vue'
)
const skillDetails = source(
  'views', 'skills', 'SkillDetailsView.vue'
)

const topicLibrary = source(
  'views', 'mentor', 'TopicLibraryView.vue'
)
const questions = source(
  'views', 'mentor', 'QuestionsView.vue'
)
const assessmentEditor = source(
  'views', 'mentor', 'AssessmentEditorView.vue'
)
const articles = source(
  'views', 'mentor', 'ArticleManagementView.vue'
)
const workload = source(
  'views', 'mentor', 'MentorWorkloadView.vue'
)
const courseTemplates = source(
  'views', 'mentor', 'CourseTemplatesView.vue'
)
const shell = source(
  'components', 'mentor', 'MentorPageShell.vue'
)

const mentorWorkingPages = [
  topicLibrary,
  questions,
  assessmentEditor,
  articles,
  workload,
  courseTemplates,
]

describe('mentor working page responsive layout', () => {
  it('reuses the already migrated shared skill workspace for mentors', () => {
    expect(skills).toContain('authStore.isMentorMode')
    expect(skills).toContain('skills-grid')
    expect(skillDetails).toContain('mentorArticlesRoute')
    expect(skillDetails).toContain('mentorTopicsRoute')
  })

  it('does not keep wide legacy tables in mentor workflows', () => {
    for (const page of mentorWorkingPages) {
      expect(page).not.toContain('UiTable')
    }
  })

  it('uses responsive entity cards for long mentor content', () => {
    expect(topicLibrary).toContain('mentor-entity-list')
    expect(questions).toContain('mentor-choice-list')
    expect(questions).toContain('mentor-entity-card')
    expect(assessmentEditor).toContain('mentor-entity-card')
    expect(articles).toContain('mentor-entity-card')
    expect(workload).toContain('mentor-entity-card')
    expect(courseTemplates).toContain('mentor-entity-card')
  })

  it('keeps the mentor shell responsive inside the global sidebar layout', () => {
    expect(shell).toContain('.mentor-entity-card')
    expect(shell).toContain('overflow-wrap: anywhere')
    expect(shell).toContain('@media (max-width: 1180px)')
    expect(shell).toContain('@media (max-width: 720px)')
    expect(shell).toContain('.mentor-choice-row')
  })

  it('keeps useful contextual mentor transitions', () => {
    expect(topicLibrary).toContain("name: 'mentor-questions'")
    expect(topicLibrary).toContain("name: 'mentor-assessment-create'")
    expect(questions).toContain("name: 'mentor-topics'")
    expect(questions).toContain("name: 'mentor-assessment-create'")
    expect(assessmentEditor).toContain("name: 'mentor-questions'")
    expect(articles).toContain("name: 'mentor-topics'")
    expect(courseTemplates).toContain("name: 'mentor-articles'")
  })

  it('uses current design tokens instead of legacy aliases', () => {
    const legacyTokens = [
      'var(--text)',
      'var(--text-secondary)',
      'var(--surface)',
      'var(--surface-secondary)',
      'var(--border)',
    ]

    for (const page of [
      ...mentorWorkingPages,
      shell,
    ]) {
      for (const token of legacyTokens) {
        expect(page).not.toContain(token)
      }
    }
  })
})
