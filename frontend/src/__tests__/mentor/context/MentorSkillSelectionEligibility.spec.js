import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

const state = vi.hoisted(() => ({
  auth: {
    isAdminMode: true,
    personId: 999,
  },
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => state.auth,
}))

vi.mock('@/api', () => ({
  membershipsApi: {
    getSkillMemberships: vi.fn(),
    getSkillMembership: vi.fn(),
  },
  skillsApi: {
    getById: vi.fn(),
  },
}))

import {
  membershipsApi,
  skillsApi,
} from '@/api'
import {
  useMentorSkills,
} from '@/composables/mentor/useMentorSkills'

function membership({
  id,
  skillId,
  personId,
  role = 1,
  status = 1,
  removedAtUtc = null,
}) {
  return {
    id,
    skillId,
    personId,
    role,
    status,
    removedAtUtc,
  }
}

describe('mentor skill selection eligibility', () => {
  beforeEach(() => {
    vi.clearAllMocks()

    state.auth.isAdminMode = true
    state.auth.personId = 999

    skillsApi.getById.mockImplementation(
      async (skillId) => ({
        data: {
          id: Number(skillId),
          name: `Навык ${skillId}`,
        },
      })
    )
  })

  it('keeps inactive memberships for history but excludes them from interactive options', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 1, skillId: 7, personId: 42 }),
        membership({ id: 2, skillId: 7, personId: 43, status: 2 }),
        membership({ id: 3, skillId: 8, personId: 44 }),
        membership({ id: 4, skillId: 9, personId: 45, role: 2 }),
      ],
    })

    const context = useMentorSkills()

    await context.loadMentorSkills()

    expect(
      context.skillMemberships.value.map((item) => item.id)
    ).toEqual([1, 2, 3])

    expect(
      context.activeSkillMemberships.value.map((item) => item.id)
    ).toEqual([1, 3])

    expect(
      context.membershipOptions.value.map((item) => item.value)
    ).toEqual(['1', '3'])

    expect(context.selectedMembershipId.value).toBe('')
  })

  it('auto-selects only when exactly one active mentor membership remains', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 10, skillId: 7, personId: 42 }),
        membership({ id: 11, skillId: 8, personId: 42, status: 2 }),
      ],
    })

    const context = useMentorSkills()

    await context.loadMentorSkills()

    expect(context.selectedMembershipId.value).toBe('10')
    expect(context.selectedMembership.value?.id).toBe(10)
  })

  it('does not resolve a selected skill through an inactive membership', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 20, skillId: 7, personId: 42 }),
        membership({ id: 21, skillId: 9, personId: 42, status: 2 }),
      ],
    })

    const context = useMentorSkills()

    await context.loadMentorSkills()

    context.selectedMembershipId.value = ''
    context.selectedSkillId.value = '9'

    expect(context.selectedMembershipId.value).toBe('')
    expect(context.selectedMembership.value).toBeNull()
  })

  it('does not guess a mentor membership when preferred skill is ambiguous', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 30, skillId: 7, personId: 42 }),
        membership({ id: 31, skillId: 7, personId: 43 }),
        membership({ id: 32, skillId: 8, personId: 44 }),
      ],
    })

    const context = useMentorSkills()

    await context.loadMentorSkills({
      preferredSkillId: 7,
    })

    expect(context.selectedMembershipId.value).toBe('')
    expect(context.selectedMembership.value).toBeNull()
  })

  it('uses an explicit preferred membership even when the skill has several mentors', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 40, skillId: 7, personId: 42 }),
        membership({ id: 41, skillId: 7, personId: 43 }),
      ],
    })

    const context = useMentorSkills()

    await context.loadMentorSkills({
      preferredSkillId: 7,
      preferredMembershipId: 41,
    })

    expect(context.selectedMembershipId.value).toBe('41')
    expect(context.selectedMembership.value?.id).toBe(41)
  })

  it('does not let the selectedSkillId compatibility setter guess among duplicate memberships', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 50, skillId: 7, personId: 42 }),
        membership({ id: 51, skillId: 7, personId: 43 }),
      ],
    })

    const context = useMentorSkills()

    await context.loadMentorSkills()
    context.selectedSkillId.value = '7'

    expect(context.selectedMembershipId.value).toBe('')
    expect(context.selectedMembership.value).toBeNull()
  })

  it('clears a stale selection when membership becomes inactive before mutation', async () => {
    membershipsApi.getSkillMemberships.mockResolvedValue({
      data: [
        membership({ id: 60, skillId: 7, personId: 999 }),
      ],
    })

    membershipsApi.getSkillMembership.mockResolvedValue({
      data: membership({
        id: 60,
        skillId: 7,
        personId: 999,
        status: 2,
      }),
    })

    state.auth.isAdminMode = false
    state.auth.personId = 999

    const context = useMentorSkills()

    await context.loadMentorSkills()

    expect(context.selectedMembershipId.value).toBe('60')

    await expect(
      context.ensureSelectedMembershipActive()
    ).rejects.toMatchObject({
      code: 'MENTOR_MEMBERSHIP_NOT_ASSIGNABLE',
    })

    expect(
      membershipsApi.getSkillMembership
    ).toHaveBeenCalledWith(60)
    expect(context.selectedMembershipId.value).toBe('')
    expect(context.selectedMembership.value).toBeNull()
  })

})
