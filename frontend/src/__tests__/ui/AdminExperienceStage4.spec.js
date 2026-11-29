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

describe('UI Stage 4 admin experience contracts', () => {
  it('provides task-oriented admin actions on Home', () => {
    const home = source('views', 'HomeView.vue')

    expect(home).toContain('adminActions')
    expect(home).toContain("name: 'admin-users'")
    expect(home).toContain("name: 'admin-teams'")
    expect(home).toContain("name: 'admin-skills'")
    expect(home).toContain("name: 'admin-mentoring'")
  })

  it('keeps destructive directory actions secondary through action menus', () => {
    const departments = source('views', 'admin', 'DepartmentsView.vue')
    const skills = source('views', 'admin', 'SkillsAdminView.vue')
    const teams = source('views', 'admin', 'TeamsView.vue')

    for (const view of [departments, skills, teams]) {
      expect(view).toContain('UiActionMenu')
    }

    expect(teams).toContain('label="Состав команды"')
  })

  it('gives user administration explicit account/profile/access sections', () => {
    const drawer = source('components', 'admin', 'AdminUserDrawer.vue')

    expect(drawer).toContain('1. Учётная запись')
    expect(drawer).toContain('2. Профиль пользователя')
    expect(drawer).toContain('3. Доступ · Роли')
    expect(drawer).toContain('Итоговые права · Только для просмотра')
  })

  it('keeps the permissions directory secondary to role management', () => {
    const roles = source('views', 'admin', 'RolesPermissionsView.vue')

    expect(roles).toContain('permissionDirectoryOpen')
    expect(roles).toContain('Показать справочник прав')
    expect(roles).toContain('v-if="permissionDirectoryOpen"')
  })

  it('reduces mentoring filter density without changing filter models', () => {
    const mentoring = source('views', 'admin', 'MentoringAssignmentsView.vue')

    expect(mentoring).toContain('advancedFiltersOpen')
    expect(mentoring).toContain('Дополнительные фильтры')
    expect(mentoring).toContain('v-model="skillFilter"')
    expect(mentoring).toContain('v-model="mentorFilter"')
    expect(mentoring).toContain('v-model="teamFilter"')
    expect(mentoring).toContain('v-model="statusFilter"')
  })

  it('presents mentoring assignment editing as semantic sections', () => {
    const drawer = source(
      'components',
      'admin',
      'AdminMentoringAssignmentDrawer.vue'
    )

    expect(drawer).toContain('1. Что назначаем')
    expect(drawer).toContain('2. Учебный период')
    expect(drawer).toContain('3. Кому назначаем')
    expect(drawer).toContain('4. Дополнительно')
  })
})
