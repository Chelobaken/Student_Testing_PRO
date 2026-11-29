import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import { ref } from 'vue'

const mocks = vi.hoisted(() => ({
  getSkillMembership: vi.fn(),
  addLoadTypeToSkillMembership: vi.fn(),
  createAssignment: vi.fn(),
  updateAssignment: vi.fn(),
  getApiErrorMessage: vi.fn((error, fallback = '') =>
    error?.message || fallback
  ),
}))

vi.mock('@/api', () => ({
  getApiErrorMessage: mocks.getApiErrorMessage,
  membershipsApi: {
    getSkillMembership: mocks.getSkillMembership,
  },
  mentoringApi: {
    addLoadTypeToSkillMembership:
      mocks.addLoadTypeToSkillMembership,
    createAssignment: mocks.createAssignment,
    updateAssignment: mocks.updateAssignment,
  },
}))

import {
  useAdminMentoringAssignmentMutations,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentMutations'

function buildState({
  create = true,
  teamIds = [30],
} = {}) {
  const assignmentForm = {
    id: create ? null : 700,
    skillMembershipId: 10,
    loadTypeId: 20,
    teamIds,
    teamId: 30,
    level: 2,
    period: 1,
    planYear: 2026,
    status: 1,
  }

  const assignmentIsCreate = ref(create)
  const assignmentSaving = ref(false)
  const assignmentFormError = ref('')
  const assignments = ref(
    create
      ? []
      : [{
          id: 700,
          skillMembershipId: 10,
          teamId: 30,
        }]
  )
  const teams = ref([
    { id: 30, name: 'КБ-30' },
    { id: 31, name: 'КБ-31' },
  ])
  const context = {
    level: 2,
    period: 1,
    planYear: 2026,
  }

  const beginAssignmentSaving = vi.fn(() => {
    assignmentSaving.value = true
  })
  const finishAssignmentSaving = vi.fn(() => {
    assignmentSaving.value = false
  })
  const failAssignmentSaving = vi.fn(() => {
    assignmentSaving.value = false
  })
  const refreshAssignments = vi.fn()
  const showNotice = vi.fn()
  const assignmentPayload = vi.fn((teamId, form = assignmentForm) => ({
    teamId,
    skillMembershipId: form.skillMembershipId,
    loadTypeId: form.loadTypeId,
    period: form.period,
    level: form.level,
    planYear: form.planYear,
    status: form.status,
  }))

  const state = useAdminMentoringAssignmentMutations({
    assignmentForm,
    assignmentIsCreate,
    assignmentSaving,
    assignmentFormError,
    assignmentValidationMessage: () => '',
    assignmentPayload,
    beginAssignmentSaving,
    finishAssignmentSaving,
    failAssignmentSaving,
    assignments,
    teams,
    teamName: (id) =>
      teams.value.find((item) => item.id === id)?.name ?? String(id),
    context,
    refreshAssignments,
    showNotice,
  })

  return {
    state,
    assignmentForm,
    assignmentFormError,
    refreshAssignments,
    showNotice,
    finishAssignmentSaving,
    failAssignmentSaving,
  }
}

describe('admin mentoring assignment mutations', () => {
  beforeEach(() => {
    vi.clearAllMocks()

    mocks.getSkillMembership.mockResolvedValue({
      data: {
        id: 10,
        role: 1,
        status: 1,
        removedAtUtc: null,
      },
    })
    mocks.addLoadTypeToSkillMembership.mockResolvedValue({})
    mocks.createAssignment.mockResolvedValue({ id: 1 })
    mocks.updateAssignment.mockResolvedValue({ id: 700 })
  })

  it('revalidates membership and binds load type before creating workload', async () => {
    const { state } = buildState()

    await state.saveAssignment()

    expect(mocks.getSkillMembership).toHaveBeenCalledWith(10)
    expect(mocks.addLoadTypeToSkillMembership).toHaveBeenCalledWith(
      10,
      expect.objectContaining({ mentoringLoadTypeId: 20 })
    )
    expect(mocks.createAssignment).toHaveBeenCalledTimes(1)
    expect(mocks.getSkillMembership.mock.invocationCallOrder[0])
      .toBeLessThan(mocks.createAssignment.mock.invocationCallOrder[0])
  })

  it('keeps failed teams selected after partial batch creation', async () => {
    mocks.createAssignment
      .mockResolvedValueOnce({ id: 1 })
      .mockRejectedValueOnce(new Error('conflict'))

    const {
      state,
      assignmentForm,
      assignmentFormError,
      finishAssignmentSaving,
      refreshAssignments,
    } = buildState({ teamIds: [30, 31] })

    await state.saveAssignment()

    expect(refreshAssignments).toHaveBeenCalledTimes(1)
    expect(finishAssignmentSaving).toHaveBeenCalledWith(
      expect.objectContaining({
        close: false,
        values: expect.objectContaining({
          teamIds: [31],
        }),
      })
    )
    expect(assignmentForm.teamIds).toEqual([30, 31])
    expect(assignmentFormError.value).toContain('КБ-31')
  })

  it('updates an existing assignment after revalidation', async () => {
    const {
      state,
      refreshAssignments,
      showNotice,
    } = buildState({ create: false })

    await state.saveAssignment()

    expect(mocks.getSkillMembership).toHaveBeenCalledWith(10)
    expect(mocks.updateAssignment).toHaveBeenCalledWith(
      700,
      expect.objectContaining({ teamId: 30 })
    )
    expect(refreshAssignments).toHaveBeenCalledTimes(1)
    expect(showNotice).toHaveBeenCalledWith(
      'success',
      'Нагрузка наставников обновлена.'
    )
  })
  it('uses one immutable form snapshot across membership revalidation and create mutation', async () => {
    let releaseMembership
    mocks.getSkillMembership.mockImplementation(() => new Promise((resolve) => {
      releaseMembership = () => resolve({
        data: {
          id: 10,
          role: 1,
          status: 1,
          removedAtUtc: null,
        },
      })
    }))

    const { state, assignmentForm } = buildState()
    const saving = state.saveAssignment()

    await vi.waitFor(() => {
      expect(mocks.getSkillMembership).toHaveBeenCalledWith(10)
    })

    assignmentForm.skillMembershipId = 99
    assignmentForm.loadTypeId = 88
    assignmentForm.teamIds = [31]
    assignmentForm.period = 2

    releaseMembership()
    await saving

    expect(mocks.addLoadTypeToSkillMembership).toHaveBeenCalledWith(
      10,
      expect.objectContaining({ mentoringLoadTypeId: 20 })
    )
    expect(mocks.createAssignment).toHaveBeenCalledTimes(1)
    expect(mocks.createAssignment).toHaveBeenCalledWith(
      expect.objectContaining({
        teamId: 30,
        skillMembershipId: 10,
        loadTypeId: 20,
        period: 1,
      })
    )
  })

})
