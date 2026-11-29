import {
  describe,
  expect,
  it,
} from 'vitest'

import navigationSource from '@/navigation/navigation.config.js?raw'
import mentoringApiSource from '@/api/mentoring.api.js?raw'
import viewSource from '@/views/admin/MentoringAssignmentsView.vue?raw'
import dataSource from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentsData.js?raw'
import editorSource from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentEditor.js?raw'
import mutationSource from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentMutations.js?raw'
import drawerSource from '@/components/admin/AdminMentoringAssignmentDrawer.vue?raw'
import loadTypeManagerSource from '@/components/admin/AdminLoadTypeManager.vue?raw'
import loadTypeStateSource from '@/composables/admin/mentoring-assignments/useAdminLoadTypeManager.js?raw'

describe('admin mentoring workload workspace', () => {
  it('uses the workspace and dedicated assignment drawer pattern instead of the legacy template table', () => {
    expect(viewSource).toContain('title="Нагрузка наставников"')
    expect(viewSource).toContain('UiFilterBar')
    expect(viewSource).toContain('AdminMentoringAssignmentDrawer')
    expect(viewSource).toContain('useAdminMentoringAssignmentEditor')
    expect(editorSource).toContain('useOverlayForm')
    expect(drawerSource).toContain('UiDrawer')
    expect(editorSource).toContain('Новое назначение нагрузки')
    expect(viewSource).not.toContain('AdminTable')
    expect(viewSource).not.toContain('Шаблоны нагрузки')
  })

  it('exposes the real mentoring-assignment fields supported by backend', () => {
    expect(drawerSource).toContain('form.hoursPerWeek')
    expect(drawerSource).toContain('form.loadTypeId')
    expect(drawerSource).toContain('form.level')
    expect(drawerSource).toContain('form.period')
    expect(drawerSource).toContain('form.planYear')
    expect(drawerSource).toContain('form.status')
    expect(drawerSource).toContain('form.courseVersionId')
    expect(drawerSource).toContain('form.notes')
    expect(editorSource).not.toContain('hoursPerWeek: 0')
  })

  it('does not create a default load type as a page-load side effect', () => {
    expect(viewSource).not.toContain('ensureDefaultLoadType')
    expect(viewSource).not.toContain('DEFAULT_LOAD_TYPE_NAME')
    expect(viewSource).not.toContain('Основная нагрузка')
    expect(viewSource).toContain('useAdminMentoringAssignmentsData')
    expect(dataSource).toContain('mentoringApi.getLoadTypes()')
    expect(viewSource).toContain('openLoadTypeManager')
    expect(viewSource).toContain('useAdminLoadTypeManager')
  })

  it('supports explicit load-type management and skill-membership binding', () => {
    expect(mentoringApiSource).toContain('updateLoadType(loadTypeId, data)')
    expect(loadTypeStateSource).toContain('mentoringApi.createLoadType(')
    expect(loadTypeStateSource).toContain('mentoringApi.updateLoadType(')
    expect(loadTypeStateSource).toContain('useOverlayForm')
    expect(loadTypeManagerSource).toContain('UiDialog')
    expect(loadTypeManagerSource).toContain('Тип нагрузки нельзя удалить через текущий backend API')
    expect(viewSource).toContain('useAdminMentoringAssignmentMutations')
    expect(mutationSource).toContain('addLoadTypeToSkillMembership(')
    expect(viewSource).toContain('AdminLoadTypeManager')
  })

  it('keeps mentor selection searchable and validates current membership before mutation', () => {
    expect(drawerSource).toContain('filter-placeholder="Поиск по ФИО или email"')
    expect(viewSource).toContain('useAdminMentoringAssignmentMutations')
    expect(mutationSource).toContain('currentAssignableMembershipIds(')
    expect(mutationSource).toContain('revalidateAssignableMentorMembershipIds')
    expect(mutationSource).toContain('MentorMembershipEligibilityError')
  })

  it('uses the new workload label in admin navigation', () => {
    expect(navigationSource).toContain("label: 'Нагрузка наставников'")
    expect(navigationSource).not.toContain("label: 'Шаблоны нагрузки'")
  })
})
