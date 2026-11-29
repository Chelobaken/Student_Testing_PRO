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

const view = source('views/admin/MentorSkillsView.vue')
const dataSource = source('composables/admin/mentor-skills/useAdminMentorSkillsData.js')

describe('admin mentor skills workspace', () => {
  it('uses relation workspace controls instead of checkbox batches', () => {
    expect(view).toContain('UiFilterBar')
    expect(view).toContain('Назначенные навыки')
    expect(view).toContain('Доступные навыки')
    expect(view).toContain('searchQuery')
    expect(view).toContain('sortMode')
    expect(view).toContain('useAdminMentorSkillsData')
    expect(dataSource).toContain('filteredAssignedSkills')
    expect(dataSource).toContain('filteredAvailableSkills')

    expect(view).not.toContain('UiCheckbox')
    expect(view).not.toContain('runBatchOperation')
    expect(view).not.toContain('availableSelection')
    expect(view).not.toContain('assignedSelection')
    expect(view).not.toContain('Назначить выбранные')
    expect(view).not.toContain('Снять выбранные')
  })

  it('keeps assignments atomic and preserves paused membership reactivation', () => {
    expect(view).toContain('assignSkillToMentor({')
    expect(view).toContain('@click="addSkill(skill)"')
    expect(view).toContain('skill.pausedMembership')
    expect(view).toContain("'Восстановить'")
    expect(view).toContain("result.action === 'reactivated'")
    expect(view).toContain('updateSkillMembershipStatus(')
    expect(dataSource).toContain('isReactivatableMentorMembership')
  })

  it('requires confirmation before removing a mentor skill relation', () => {
    expect(view).toContain('UiDialog')
    expect(view).toContain('Снять навык с наставника?')
    expect(view).toContain('@click="requestRemoveSkill(skill)"')
    expect(view).toContain('status: REMOVED_STATUS')
    expect(view).toContain('история сохранится')
  })

  it('provides searchable mentor selection for large mentor lists', () => {
    expect(view).toContain(':filter="true"')
    expect(view).toContain('filter-placeholder="Поиск по ФИО или email"')
    expect(dataSource).toContain('mentor?.email')
    expect(dataSource).toContain('`${personName(mentor)} · ${email}`')
  })

  it('protects mentor context around mutations and stale read refreshes', () => {
    expect(view.match(/const targetMentorId/g)).toHaveLength(2)
    expect(view).toContain('Number(mentorId.value) !==')
    expect(view).toContain(':disabled="loading || saving"')
    expect(dataSource.match(/createLatestRequestGuard\(\)/g)).toHaveLength(2)
    expect(view).toContain('@media (max-width: 960px)')
    expect(view).toContain('@media (max-width: 640px)')
  })
})
