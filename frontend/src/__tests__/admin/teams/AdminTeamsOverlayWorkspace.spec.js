// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

const teamsView = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'views',
    'admin',
    'TeamsView.vue'
  ),
  'utf8'
)

const teamsData = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'composables',
    'admin',
    'teams',
    'useAdminTeamsData.js'
  ),
  'utf8'
)

describe('admin teams overlay workspace', () => {
  it('uses a searchable workspace instead of an inline editor and legacy table', () => {
    expect(teamsView).toContain('UiFilterBar')
    expect(teamsView).toContain('filteredTeams')
    expect(teamsView).toContain('departmentFilter')
    expect(teamsView).toContain('sortMode')
    expect(teamsView).toContain('resetFilters')
    expect(teamsView).not.toContain('AdminTable')
    expect(teamsView).not.toContain('window.scrollTo')
  })

  it('creates and edits teams through the shared dialog lifecycle', () => {
    expect(teamsView).toContain('useOverlayForm')
    expect(teamsView).toContain('teamDialogModel')
    expect(teamsView).toContain('openCreateTeam')
    expect(teamsView).toContain('openEditTeam')
    expect(teamsView).toContain('UiUnsavedChangesConfirm')
    expect(teamsView).toContain('requestClose')
  })

  it('uses an application confirmation dialog for deletion', () => {
    expect(teamsView).toContain('deleteConfirmVisible')
    expect(teamsView).toContain('title="Удалить команду?"')
    expect(teamsView).toContain('requestDeleteTeam')
    expect(teamsView).not.toContain('window.confirm')
  })

  it('preserves the existing team and department API contracts across the new data boundary', () => {
    expect(teamsView).toContain('useAdminTeamsData()')
    expect(teamsData).toContain('departmentsApi.getAll()')
    expect(teamsData).toContain('teamsApi.getAll()')
    expect(teamsView).toContain('teamsApi.create(payload)')
    expect(teamsView).toContain('teamsApi.update(')
    expect(teamsView).toContain('teamsApi.remove(team.id)')
  })

  it('matches backend field limits and protects the unique team code before submit', () => {
    expect(teamsView).toContain('name.length > 200')
    expect(teamsView).toContain('code.length > 50')
    expect(teamsView).toContain('Команда с кодом «${code}» уже существует.')
    expect(teamsView).toContain(
      "field: 'departmentId', message: 'Выберите департамент.'"
    )
    expect(teamsView).toContain(
      'setFormFieldError('
    )
  })

  it('keeps workspace filters outside the CRUD lifecycle', () => {
    const saveStart = teamsView.indexOf('async function saveTeam()')
    const saveEnd = teamsView.indexOf('async function deleteTeam()')
    const saveSource = teamsView.slice(saveStart, saveEnd)

    expect(saveSource).not.toContain('resetFilters()')
    expect(saveSource).toContain('await loadData()')
    expect(saveSource).toContain('finishSaving({ close: true })')
  })
})
