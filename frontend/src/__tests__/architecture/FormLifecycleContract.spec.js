// @vitest-environment node

import {
  readFileSync,
} from 'node:fs'
import {
  resolve,
} from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

function source(relativePath) {
  return readFileSync(
    resolve(
      process.cwd(),
      'src',
      relativePath
    ),
    'utf8'
  )
}

describe('form lifecycle contract', () => {
  it.each([
    [
      'teams',
      'views/admin/TeamsView.vue',
      'teamFormElement',
    ],
    [
      'departments',
      'views/admin/DepartmentsView.vue',
      'departmentFormElement',
    ],
    [
      'skills',
      'views/admin/SkillsAdminView.vue',
      'skillFormElement',
    ],
    [
      'mentor topics',
      'views/mentor/TopicLibraryView.vue',
      'topicFormElement',
    ],
  ])(
    '%s clears stale field errors and can focus the invalid control',
    (
      _name,
      relativePath,
      formRef
    ) => {
      const view = source(
        relativePath
      )

      expect(view).toContain(
        'clearFormFieldError'
      )
      expect(view).toContain(
        'focusFirstInvalidField'
      )
      expect(view).toContain(
        `ref="${formRef}"`
      )
      expect(view).toContain(
        '@update:model-value='
      )
    }
  )

  it('extends field-error lifecycle to question and article editors', () => {
    const questions = source(
      'views/mentor/QuestionsView.vue'
    )
    const questionMutations = source(
      'composables/questions/useQuestionMutations.js'
    )
    const articles = source(
      'views/mentor/ArticleManagementView.vue'
    )
    const articleDrawer = source(
      'components/mentor/ArticleEditorDrawer.vue'
    )
    const articleSave = source(
      'composables/articles/useArticleSaveFlow.js'
    )

    expect(questions).toContain(
      'formFieldErrors'
    )
    expect(questions).toContain(
      'focusFirstInvalidField'
    )
    expect(questionMutations).toContain(
      'presentApiError'
    )
    expect(questionMutations).toContain(
      'FORM_FIELD_ERROR_SUMMARY'
    )

    expect(articles).toContain(
      'formFieldErrors'
    )
    expect(articleDrawer).toContain(
      'focusFirstInvalidField'
    )
    expect(articleDrawer).toContain(
      "emit('field-change', 'title')"
    )
    expect(articleSave).toContain(
      'structuredFieldErrors'
    )
    expect(articleSave).toContain(
      'FORM_FIELD_ERROR_SUMMARY'
    )
    expect(articleSave).toContain(
      'getApiErrorMessage'
    )
    expect(articleSave).toContain(
      'Статья уже создана'
    )
  })

  it('keeps double-submit protection in migrated mutation flows', () => {
    const teams = source(
      'views/admin/TeamsView.vue'
    )
    const departments = source(
      'views/admin/DepartmentsView.vue'
    )
    const skills = source(
      'views/admin/SkillsAdminView.vue'
    )
    const topics = source(
      'composables/mentor/useMentorTopicMutations.js'
    )

    expect(teams).toContain(
      'if (saving.value)'
    )
    expect(departments).toContain(
      'if (saving.value)'
    )
    expect(skills).toContain(
      'if (saving.value)'
    )
    expect(topics).toContain(
      'if (saving?.value)'
    )
  })
})
