// @vitest-environment node

import { readFileSync } from 'node:fs'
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

describe('runtime error consistency', () => {
  it('uses the shared code-first presentation contract for destructive CRUD errors', () => {
    const departments = source('views/admin/DepartmentsView.vue')
    const skills = source('views/admin/SkillsAdminView.vue')
    const teams = source('views/admin/TeamsView.vue')

    for (const view of [departments, skills, teams]) {
      expect(view).toContain('presentApiError(')
      expect(view).toContain("context: 'delete'")
      expect(view).toContain('codeMessages:')
      expect(view).toContain('conflictMessage:')
      expect(view).toContain('forbiddenMessage:')
      expect(view).toContain('notFoundMessage:')
    }

    expect(departments).toContain(
      'API_ERROR_CODES.DEPARTMENT_HAS_DEPENDENCIES'
    )
    expect(skills).toContain(
      'API_ERROR_CODES.SKILL_HAS_DEPENDENCIES'
    )
    expect(teams).toContain(
      'API_ERROR_CODES.TEAM_HAS_DEPENDENCIES'
    )

    expect(departments).toContain(
      'Департамент используется связанными командами'
    )
    expect(skills).toContain(
      'Навык используется департаментами, статьями, ассессментами'
    )
    expect(teams).toContain(
      'Команда используется назначениями, участниками, результатами'
    )
  })

  it('clears stale entities and reports a dedicated route-resource state', () => {
    const skill = source('views/skills/SkillDetailsView.vue')
    const article = source('views/articles/ArticleDetailsView.vue')

    expect(skill).toContain('skill.value = null')
    expect(skill).toContain('presentApiError(')
    expect(skill).toContain("context: 'route-resource'")
    expect(skill).toContain(
      'Навык больше не существует или недоступен.'
    )

    expect(article).toContain('article.value = null')
    expect(article).toContain('materials.value = []')
    expect(article).toContain('assessments.value = []')
    expect(article).toContain('presentApiError(')
    expect(article).toContain("context: 'route-resource'")
    expect(article).toContain(
      'Статья больше не существует или недоступна.'
    )
  })

  it('preserves existing partial-failure recovery instead of pretending multi-step saves are atomic', () => {
    const articleSave = source(
      'composables/articles/useArticleSaveFlow.js'
    )
    const users = source(
      'views/admin/UsersView.vue'
    )

    expect(articleSave).toContain(
      'partialCreateState.value = {'
    )
    expect(articleSave).toContain(
      'Статья уже создана, но не удалось сохранить связанные ассессменты или материалы'
    )
    expect(articleSave).toContain(
      'retryingPartialCreate'
    )

    expect(users).toContain(
      'let completedSteps = 0'
    )
    expect(users).toContain(
      'await loadData({ clearMessage: false })'
    )
    expect(users).toContain(
      'Часть предыдущих изменений уже была применена; форма синхронизирована с сервером.'
    )
  })
})
