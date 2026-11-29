import {
  reactive,
  ref,
} from 'vue'
import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

const {
  getTemplates,
  getVersions,
  getArticles,
  getArticleAssignments,
} = vi.hoisted(() => ({
  getTemplates: vi.fn(),
  getVersions: vi.fn(),
  getArticles: vi.fn(),
  getArticleAssignments: vi.fn(),
}))

vi.mock('@/api', () => ({
  coursesApi: {
    getTemplates,
    getVersions,
  },
  articlesApi: { getAll: getArticles },
  mentoringApi: { getArticleAssignments },
  getApiErrorMessage: (_error, fallback) => fallback,
}))

import {
  useAdminMentoringAssignmentEditor,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentEditor'

function setup() {
  const context = reactive({
    period: '1',
    level: '2',
    planYear: '2026',
  })
  const memberships = [
    {
      id: 11,
      skillId: 5,
      personId: 101,
      role: 1,
      status: 1,
      removedAtUtc: null,
    },
    {
      id: 12,
      skillId: 5,
      personId: 102,
      role: 1,
      status: 2,
      removedAtUtc: null,
    },
  ]
  const assignments = ref([
    {
      id: 90,
      skillMembershipId: 11,
      teamId: 21,
      loadTypeId: 31,
      level: 2,
      period: 1,
      planYear: 2026,
      hoursPerWeek: 2,
      status: 1,
      notes: '',
    },
  ])
  const teams = ref([
    { id: 21, name: 'КБ-21', code: '21' },
    { id: 22, name: 'КБ-22', code: '22' },
  ])
  const mentorMemberships = ref(memberships)
  const loadTypes = ref([
    { id: 31, name: 'Статьи' },
  ])

  const editor = useAdminMentoringAssignmentEditor({
    context,
    assignments,
    teams,
    mentorMemberships,
    loadTypes,
    membershipById: (id) => memberships.find(
      (item) => Number(item.id) === Number(id)
    ) ?? null,
    mentorMembershipLabel: (item) => `Mentor ${item.id}`,
  })

  return {
    editor,
    assignments,
  }
}

beforeEach(() => {
  getTemplates.mockReset()
  getVersions.mockReset()
})

describe('useAdminMentoringAssignmentEditor', () => {
  it('opens create state from current period and filters eligible mentors/teams', () => {
    const { editor } = setup()

    editor.openCreateAssignment()
    editor.assignmentForm.skillId = '5'
    editor.teamSearchQuery.value = '22'

    expect(editor.assignmentForm).toMatchObject({
      period: '1',
      level: '2',
      planYear: '2026',
    })
    expect(editor.assignmentDrawerTitle.value).toBe('Новое назначение нагрузки')
    expect(editor.mentorOptionsForForm.value.map((item) => item.value)).toEqual(['11'])
    expect(editor.filteredTeamsForCreate.value.map((item) => item.id)).toEqual([22])
  })

  it('detects duplicate team-period assignments and validates a valid create form', () => {
    const { editor } = setup()

    editor.openCreateAssignment()
    Object.assign(editor.assignmentForm, {
      skillId: '5',
      skillMembershipId: '11',
      teamIds: [21],
      loadTypeId: '31',
      hoursPerWeek: '2',
      status: '1',
    })

    expect(editor.teamHasConflict(21)).toBe(true)
    expect(editor.assignmentValidationMessage()).toContain('уже существует')

    editor.assignmentForm.teamIds = [22]
    expect(editor.assignmentValidationMessage()).toBe('')
    expect(editor.assignmentPayload(22)).toMatchObject({
      skillMembershipId: 11,
      teamId: 22,
      loadTypeId: 31,
      period: 1,
      level: 2,
      planYear: 2026,
      hoursPerWeek: 2,
      status: 1,
    })
  })

  it('keeps the current inactive mentor membership available while editing', async () => {
    const { editor, assignments } = setup()
    assignments.value[0].skillMembershipId = 12

    getTemplates.mockResolvedValue({ data: [] })
    getArticleAssignments.mockResolvedValue({ data: [] })

    await editor.openEditAssignment(assignments.value[0])

    expect(editor.assignmentIsCreate.value).toBe(false)
    expect(editor.mentorOptionsForForm.value).toEqual([
      expect.objectContaining({ value: '11', disabled: false }),
      expect.objectContaining({ value: '12', disabled: false }),
    ])
  })

  it('loads course versions for the selected mentor and skill', async () => {
    const { editor } = setup()

    getTemplates.mockResolvedValue({
      data: [{ id: 41, name: 'Основной курс' }],
    })
    getVersions.mockResolvedValue({
      data: [{
        id: 51,
        versionNumber: 3,
        title: 'Осень',
        published: true,
      }],
    })
    getArticles.mockResolvedValue({ data: [{ id: 1 }, { id: 2 }] })

    editor.openCreateAssignment()
    editor.assignmentForm.skillId = '5'
    editor.assignmentForm.skillMembershipId = '11'

    await editor.onAssignmentMentorChange()

    expect(getTemplates).toHaveBeenCalledWith({
      skillId: 5,
      authorPersonId: 101,
    })
    expect(getVersions).toHaveBeenCalledWith(41)
    expect(editor.courseVersionOptions.value).toEqual([
      { value: '', label: 'Без версии курса' },
      {
        value: '51',
        label: 'Основной курс · версия 3 · Осень · опубликована · статей: 2',
      },
    ])
    expect(getArticles).toHaveBeenCalledWith({ courseVersionId: 51 })
    editor.assignmentForm.courseVersionId = '51'
    expect(editor.courseVersionWarning.value).toBeNull()
  })

  it('warns that an empty course version hides all articles from the team', async () => {
    const { editor } = setup()

    getTemplates.mockResolvedValue({ data: [{ id: 41, name: 'Основной курс' }] })
    getVersions.mockResolvedValue({ data: [{ id: 52, versionNumber: 1, title: 'Пустая', published: true }] })
    getArticles.mockResolvedValue({ data: [] })

    editor.openCreateAssignment()
    editor.assignmentForm.skillId = '5'
    editor.assignmentForm.skillMembershipId = '11'
    await editor.onAssignmentMentorChange()
    editor.assignmentForm.courseVersionId = '52'

    expect(editor.courseVersionWarning.value).toEqual(
      expect.objectContaining({ variant: 'warning' })
    )
  })

  it('does not warn about an empty version when the workload has separately assigned articles', async () => {
    const { editor, assignments } = setup()

    getTemplates.mockResolvedValue({ data: [{ id: 41, name: 'Основной курс' }] })
    getVersions.mockResolvedValue({ data: [{ id: 52, versionNumber: 1, title: 'Пустая', published: true }] })
    getArticles.mockResolvedValue({ data: [] })
    getArticleAssignments.mockResolvedValue({ data: [{ id: 7, status: 1 }] })

    await editor.openEditAssignment({ ...assignments.value[0], courseVersionId: 52 })
    await Promise.resolve()

    expect(getArticleAssignments).toHaveBeenCalledWith({ mentoringAssignmentId: assignments.value[0].id })
    expect(editor.courseVersionWarning.value).toEqual(
      expect.objectContaining({ variant: 'info' })
    )
  })
})
