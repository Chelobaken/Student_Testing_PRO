// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

const skillsView = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'views',
    'admin',
    'SkillsAdminView.vue'
  ),
  'utf8'
)

const skillsDataSource = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'composables',
    'admin',
    'skills',
    'useAdminSkillsData.js'
  ),
  'utf8'
)

describe('admin skills overlay workspace', () => {
  it('uses a searchable workspace instead of an inline editor and legacy table', () => {
    expect(skillsView).toContain('UiFilterBar')
    expect(skillsView).toContain('filteredSkills')
    expect(skillsView).toContain('descriptionFilter')
    expect(skillsView).toContain('sortMode')
    expect(skillsView).toContain('resetFilters')
    expect(skillsView).not.toContain('AdminTable')
  })

  it('creates and edits skills through the shared dialog lifecycle', () => {
    expect(skillsView).toContain('useOverlayForm')
    expect(skillsView).toContain('skillDialogModel')
    expect(skillsView).toContain('openCreateSkill')
    expect(skillsView).toContain('openEditSkill')
    expect(skillsView).toContain('UiUnsavedChangesConfirm')
    expect(skillsView).toContain('requestClose')
  })

  it('uses an application confirmation dialog for deletion', () => {
    expect(skillsView).toContain('deleteConfirmVisible')
    expect(skillsView).toContain('title="Удалить навык?"')
    expect(skillsView).toContain('requestDeleteSkill')
    expect(skillsView).not.toContain('window.confirm')
  })

  it('preserves the existing skill API contract across read and mutation layers', () => {
    expect(skillsView).toContain('useAdminSkillsData')
    expect(skillsDataSource).toContain('skillsApi.getAll()')
    expect(skillsDataSource).toContain('createLatestRequestGuard')
    expect(skillsView).toContain('skillsApi.create(payload)')
    expect(skillsView).toContain('skillsApi.update(')
    expect(skillsView).toContain('skillsApi.remove(skill.id)')
  })

  it('matches backend field limits and protects the unique skill name before submit', () => {
    expect(skillsView).toContain('name.length > 200')
    expect(skillsView).toContain('description.length > 1000')
    expect(skillsView).toContain('Навык «${name}» уже существует.')
  })

  it('keeps workspace filters outside the CRUD lifecycle', () => {
    const saveStart = skillsView.indexOf('async function saveSkill()')
    const saveEnd = skillsView.indexOf('async function deleteSkill()')
    const saveSource = skillsView.slice(saveStart, saveEnd)

    expect(saveSource).not.toContain('resetFilters()')
    expect(saveSource).toContain('await loadSkills()')
    expect(saveSource).toContain('finishSaving({ close: true })')
  })
})
