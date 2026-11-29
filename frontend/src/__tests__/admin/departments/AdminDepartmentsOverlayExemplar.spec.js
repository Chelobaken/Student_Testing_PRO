// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

const departmentsView = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'views',
    'admin',
    'DepartmentsView.vue'
  ),
  'utf8'
)

const departmentsData = readFileSync(
  resolve(
    process.cwd(),
    'src',
    'composables',
    'admin',
    'departments',
    'useAdminDepartmentsData.js'
  ),
  'utf8'
)

describe('admin departments overlay exemplar', () => {
  it('uses a searchable workspace instead of an inline editor and legacy table', () => {
    expect(departmentsView).toContain('UiFilterBar')
    expect(departmentsView).toContain('filteredDepartments')
    expect(departmentsView).toContain('descriptionFilter')
    expect(departmentsView).toContain('sortMode')
    expect(departmentsView).toContain('resetFilters')
    expect(departmentsView).not.toContain('AdminTable')
  })

  it('creates and edits departments through the shared dialog lifecycle', () => {
    expect(departmentsView).toContain('useOverlayForm')
    expect(departmentsView).toContain('departmentDialogModel')
    expect(departmentsView).toContain('openCreateDepartment')
    expect(departmentsView).toContain('openEditDepartment')
    expect(departmentsView).toContain('UiUnsavedChangesConfirm')
    expect(departmentsView).toContain('requestClose')
  })

  it('uses an application confirmation dialog for deletion', () => {
    expect(departmentsView).toContain('deleteConfirmVisible')
    expect(departmentsView).toContain('title="Удалить департамент?"')
    expect(departmentsView).toContain('requestDeleteDepartment')
    expect(departmentsView).not.toContain('window.confirm')
  })

  it('preserves the existing department API contract', () => {
    expect(departmentsData).toContain('departmentsApi.getAll()')
    expect(departmentsData).toContain('createLatestRequestGuard')
    expect(departmentsView).toContain('departmentsApi.create(payload)')
    expect(departmentsView).toContain('departmentsApi.update(')
    expect(departmentsView).toContain('departmentsApi.remove(department.id)')
  })

  it('matches backend field limits and protects the unique department code before submit', () => {
    expect(departmentsView).toContain('name.length > 200')
    expect(departmentsView).toContain('code.length > 50')
    expect(departmentsView).toContain('description.length > 1000')
    expect(departmentsView).toContain('Департамент с кодом')
  })

  it('keeps workspace filters outside the CRUD lifecycle', () => {
    const saveStart = departmentsView.indexOf('async function saveDepartment()')
    const saveEnd = departmentsView.indexOf('async function deleteDepartment()')
    const saveSource = departmentsView.slice(saveStart, saveEnd)

    expect(saveSource).not.toContain('resetFilters()')
    expect(saveSource).toContain('await loadDepartments()')
    expect(saveSource).toContain('finishSaving({ close: true })')
  })
})
