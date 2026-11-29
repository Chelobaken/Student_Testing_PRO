import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  findReactivatableMentorMembership,
  isAssignableMentorMembership,
  isReactivatableMentorMembership,
} from '@/utils/mentorMembershipEligibility'
import {
  assignSkillToMentor,
} from '@/utils/mentorSkillAssignment'

describe('mentor skill membership state', () => {
  const api = {
    addPersonToSkill: vi.fn(),
    updateSkillMembership: vi.fn(),
  }

  beforeEach(() => {
    vi.clearAllMocks()
    api.addPersonToSkill.mockResolvedValue({
      data: { id: 900 },
    })
    api.updateSkillMembership.mockResolvedValue({
      data: {},
    })
  })

  it('treats status 2 as paused, not active', () => {
    const membership = {
      id: 44,
      personId: 7,
      skillId: 5,
      role: 1,
      status: 2,
      removedAtUtc: null,
    }

    expect(isAssignableMentorMembership(membership)).toBe(false)
    expect(isReactivatableMentorMembership(membership)).toBe(true)
    expect(
      findReactivatableMentorMembership([membership], 7, 5)
    ).toEqual(membership)
  })

  it('reactivates a paused membership instead of creating a duplicate', async () => {
    const memberships = [
      {
        id: 44,
        personId: 7,
        skillId: 5,
        role: 1,
        status: 2,
        removedAtUtc: null,
        notes: 'Старое примечание',
      },
    ]

    const result = await assignSkillToMentor({
      api,
      memberships,
      personId: 7,
      skillId: 5,
      notes: '',
    })

    expect(api.updateSkillMembership).toHaveBeenCalledWith(
      44,
      {
        status: 1,
        notes: 'Старое примечание',
      }
    )
    expect(api.addPersonToSkill).not.toHaveBeenCalled()
    expect(result).toEqual({
      skillId: 5,
      membershipId: 44,
      action: 'reactivated',
    })
  })

  it('creates a new membership when no paused non-removed membership exists', async () => {
    await assignSkillToMentor({
      api,
      memberships: [],
      personId: 7,
      skillId: 5,
      notes: 'Новая нагрузка',
    })

    expect(api.addPersonToSkill).toHaveBeenCalledWith(
      5,
      {
        personId: 7,
        role: 1,
        notes: 'Новая нагрузка',
      }
    )
    expect(api.updateSkillMembership).not.toHaveBeenCalled()
  })
  it('can execute a single assignment independently for resilient batch flows', async () => {
    const result = await assignSkillToMentor({
      api,
      memberships: [],
      personId: 7,
      skillId: 5,
      notes: 'Новая нагрузка',
    })

    expect(result).toEqual({
      skillId: 5,
      membershipId: 900,
      action: 'created',
    })
    expect(api.addPersonToSkill).toHaveBeenCalledTimes(1)
  })

})
