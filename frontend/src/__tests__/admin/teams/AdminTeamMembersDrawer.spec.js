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
    resolve(
      process.cwd(),
      'src',
      ...relativePath.split('/')
    ),
    'utf8'
  )
}

const teamsView = source('views/admin/TeamsView.vue')
const teamMembers = source('composables/admin/teams/useAdminTeamMembers.js')
const membersDrawer = source('components/admin/AdminTeamMembersDrawer.vue')

describe('admin team members drawer', () => {
  it('keeps TeamsView as the composition boundary and delegates the member workspace', () => {
    expect(teamsView).toContain('AdminTeamMembersDrawer')
    expect(teamsView).toContain('useAdminTeamMembers()')
    expect(teamsView).toContain('label="Состав команды"')
    expect(teamsView).toContain('openTeamMembers(team)')
    expect(teamsView).not.toContain('membershipsApi.')
    expect(teamsView).not.toContain('usersApi.getPeople')
  })

  it('keeps the drawer UI outside the page-level view', () => {
    expect(membersDrawer).toContain('<UiDrawer')
    expect(membersDrawer).toContain('Текущие участники')
    expect(membersDrawer).toContain('Доступные сотрудники')
    expect(membersDrawer).toContain('title="Убрать сотрудника из команды?"')
    expect(membersDrawer).toContain('Историческая запись назначения сохранится в системе.')
    expect(membersDrawer).not.toContain("from '@/api'")
  })

  it('loads only employee candidates while keeping all people for current-member labels', () => {
    expect(teamMembers).toContain('usersApi.getPeople()')
    expect(teamMembers).toContain("role: EMPLOYEE_APP_ROLE")
    expect(teamMembers).toContain("const EMPLOYEE_APP_ROLE = 'EMPLOYEE'")
    expect(membersDrawer).toContain('personName(personById(membership.personId))')
  })

  it('uses existing membership endpoints and keeps the backend contract unchanged', () => {
    expect(teamMembers).toContain('membershipsApi.getTeamMemberships({')
    expect(teamMembers).toContain('membershipsApi.addPersonToTeam(')
    expect(teamMembers).toContain('membershipsApi.updateTeamMembershipStatus(')
    expect(teamMembers).toContain('role: EMPLOYEE_TEAM_ROLE')
    expect(teamMembers).toContain('{ status: REMOVED_MEMBERSHIP_STATUS }')
  })

  it('reactivates paused membership instead of creating a conflicting duplicate', () => {
    expect(teamMembers).toContain('pausedEmployeeMembership(personId)')
    expect(teamMembers).toContain('PAUSED_MEMBERSHIP_STATUS')
    expect(teamMembers).toContain('{ status: ACTIVE_MEMBERSHIP_STATUS }')
    expect(teamMembers).toContain("? 'Вернуть в команду'")
  })

  it('keeps search and atomic mutation loading state inside the member boundary', () => {
    expect(teamMembers).toContain('memberSearch')
    expect(teamMembers).toContain('filteredCurrentEmployeeMemberships')
    expect(teamMembers).toContain('filteredAvailableEmployees')
    expect(teamMembers).toContain('addingPersonId')
    expect(teamMembers).toContain('removingMembershipId')
    expect(membersDrawer).toContain(':loading="addingPersonId === person.id"')
    expect(membersDrawer).toContain(':loading="removingMembershipId === membership.id"')
  })
})
