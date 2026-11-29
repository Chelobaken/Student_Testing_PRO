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

const topics = source('views', 'mentor', 'TopicLibraryView.vue')
const questions = source('views', 'mentor', 'QuestionsView.vue')
const questionEditorState = source('composables', 'questions', 'useQuestionEditorState.js')
const articles = source('views', 'mentor', 'ArticleManagementView.vue')
const articleDrawer = source('components', 'mentor', 'ArticleEditorDrawer.vue')
const templates = source('views', 'mentor', 'CourseTemplatesView.vue')
const courseTemplateEditors = source('composables', 'course-templates', 'useCourseTemplateEditors.js')
const courseTemplateDrawer = source('components', 'mentor', 'CourseTemplateEditorDrawer.vue')
const courseVersionDrawer = source('components', 'mentor', 'CourseVersionEditorDrawer.vue')
const workload = source('views', 'mentor', 'MentorWorkloadView.vue')
const assessmentEditor = source('views', 'mentor', 'AssessmentEditorView.vue')

const mentorPages = [
  topics,
  questions,
  articles,
  templates,
  workload,
  assessmentEditor,
]

describe('mentor section final UI audit', () => {
  it('uses the approved workspace and overlay pattern for CRUD collections', () => {
    expect(topics).toContain('UiFilterBar')
    expect(topics).toContain('UiDialog')
    expect(topics).toContain('useOverlayForm')

    expect(questions).toContain('UiFilterBar')
    expect(questions).toContain('UiDrawer')
    expect(questions).toContain('useQuestionEditorState')
    expect(questionEditorState).toContain('useOverlayForm')

    expect(templates).toContain('UiFilterBar')
    expect(templates).toContain('useCourseTemplateEditors')
    expect(templates).toContain('<CourseTemplateEditorDrawer')
    expect(templates).toContain('<CourseVersionEditorDrawer')
    expect(courseTemplateEditors).toContain('useOverlayForm')
    expect(courseTemplateDrawer).toContain('<UiDrawer')
    expect(courseVersionDrawer).toContain('<UiDrawer')

    expect(articles).toContain('UiFilterBar')
    expect(articles).toContain('useOverlayForm')
    expect(articles).toContain('<ArticleEditorDrawer')
    expect(articleDrawer).toContain('<UiDrawer')
  })

  it('keeps complex assessment creation as a dedicated route instead of forcing it into a drawer', () => {
    expect(assessmentEditor).toContain('MentorPageShell')
    expect(assessmentEditor).not.toContain('UiDrawer')
    expect(assessmentEditor).not.toContain('useOverlayForm')
  })

  it('keeps personal workload read-only while still searchable', () => {
    expect(workload).toContain('UiFilterBar')
    expect(workload).toContain('filteredAssignments')
    expect(workload).not.toContain('UiDrawer')
    expect(workload).not.toContain('createAssignment')
  })

  it('contains no legacy wide table or history-back navigation in mentor working pages', () => {
    for (const page of mentorPages) {
      expect(page).not.toContain('UiTable')
      expect(page).not.toContain('router.back()')
      expect(page).not.toContain('window.confirm')
    }
  })

  it('keeps user-friendly matching editing in the question drawer', () => {
    expect(questions).toContain('MatchingPairsEditor')
    expect(questions).not.toContain('left -> right')
  })
})
