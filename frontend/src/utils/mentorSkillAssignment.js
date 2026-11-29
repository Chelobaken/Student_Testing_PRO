import {
  findReactivatableMentorMembership,
  MENTOR_SKILL_ROLE,
} from '@/utils/mentorMembershipEligibility'

export async function assignSkillToMentor({
  api,
  memberships = [],
  personId,
  skillId,
  notes = '',
}) {
  const normalizedPersonId = Number(personId)
  const normalizedSkillId = Number(skillId)
  const normalizedNotes = String(notes ?? '').trim() || null

  const pausedMembership = findReactivatableMentorMembership(
    memberships,
    normalizedPersonId,
    normalizedSkillId
  )

  if (pausedMembership) {
    await api.updateSkillMembership(
      pausedMembership.id,
      {
        status: 1,
        notes:
          normalizedNotes ??
          pausedMembership.notes ??
          null,
      }
    )

    return {
      skillId: normalizedSkillId,
      membershipId: Number(pausedMembership.id),
      action: 'reactivated',
    }
  }

  const response = await api.addPersonToSkill(
    normalizedSkillId,
    {
      personId: normalizedPersonId,
      role: MENTOR_SKILL_ROLE,
      notes: normalizedNotes,
    }
  )

  return {
    skillId: normalizedSkillId,
    membershipId: Number(response?.data?.id ?? 0) || null,
    action: 'created',
  }
}
