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

const view = source('views/admin/DepartmentSkillsView.vue')

const dataSource = source('composables/admin/department-skills/useAdminDepartmentSkillsData.js')

describe('admin department skills workspace', () => {
  it('uses the shared workspace controls instead of checkbox batches', () => {
    expect(view).toContain('UiFilterBar')
    expect(view).toContain('UiSelect')
    expect(view).toContain('Назначенные навыки')
    expect(view).toContain('Доступные навыки')

    expect(view).not.toContain('UiCheckbox')
    expect(view).not.toContain('runBatchOperation')
    expect(view).not.toContain('addSelection')
    expect(view).not.toContain('removeSelection')
  })

  it('keeps department skill mutations explicit and atomic', () => {
    expect(view).toContain('departmentsApi.addSkill(')
    expect(view).toContain('departmentsApi.removeSkill(')
    expect(view).toContain('@click="addSkill(skill)"')
    expect(view).toContain('@click="requestRemoveSkill(skill)"')
    expect(view).toContain('UiDialog')
    expect(view).toContain('Убрать навык из департамента?')
  })

  it('keeps stale department context guards in the read layer and mutation context guards in the view', () => {
    expect(view).toContain('useAdminDepartmentSkillsData')
    expect(dataSource).toContain('assignedSkillsRequest.begin()')
    expect(dataSource).toContain('assignedSkillsRequest.isCurrent(')
    expect(dataSource).toContain('baseRequest.begin()')
    expect(view.match(/const targetDepartmentId/g)).toHaveLength(2)
    expect(view).toContain(':disabled="loading || saving"')
  })

  it('provides search and sorting through the data layer and keeps mobile stacking in the view', () => {
    expect(dataSource).toContain('searchQuery')
    expect(dataSource).toContain('sortMode')
    expect(dataSource).toContain('filterResultText')
    expect(view).toContain('@media (max-width: 960px)')
    expect(view).toContain('@media (max-width: 640px)')
  })
})
