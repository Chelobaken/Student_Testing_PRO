export const MENTOR_SKILL_ROLE = 1
export const ACTIVE_SKILL_MEMBERSHIP_STATUS = 1
export const PAUSED_SKILL_MEMBERSHIP_STATUS = 2

export class MentorMembershipEligibilityError extends Error {
  constructor(
    message =
      'Назначение наставника больше не активно. Выберите навык наставника заново.',
    {
      membershipId = null,
      skillId = null,
      personId = null,
    } = {}
  ) {
    super(message)
    this.name = 'MentorMembershipEligibilityError'
    this.code = 'MENTOR_MEMBERSHIP_NOT_ASSIGNABLE'
    this.membershipId = membershipId
    this.skillId = skillId
    this.personId = personId
  }
}

function positiveNumber(value) {
  const number = Number(value)

  return Number.isFinite(number) && number > 0
    ? number
    : null
}

export function isAssignableMentorMembership(membership) {
  return (
    Number(membership?.role) ===
      MENTOR_SKILL_ROLE &&
    Number(membership?.status) ===
      ACTIVE_SKILL_MEMBERSHIP_STATUS &&
    !membership?.removedAtUtc
  )
}

export function assertAssignableMentorMembership(
  membership,
  {
    expectedMembershipId = null,
    expectedSkillId = null,
    expectedPersonId = null,
  } = {}
) {
  const membershipId = positiveNumber(
    membership?.id
  )
  const skillId = positiveNumber(
    membership?.skillId
  )
  const personId = positiveNumber(
    membership?.personId
  )

  const expectedMembership = positiveNumber(
    expectedMembershipId
  )
  const expectedSkill = positiveNumber(
    expectedSkillId
  )
  const expectedPerson = positiveNumber(
    expectedPersonId
  )

  const contextMatches =
    (!expectedMembership ||
      membershipId === expectedMembership) &&
    (!expectedSkill ||
      skillId === expectedSkill) &&
    (!expectedPerson ||
      personId === expectedPerson)

  if (
    !isAssignableMentorMembership(
      membership
    ) ||
    !contextMatches
  ) {
    throw new MentorMembershipEligibilityError(
      'Назначение наставника больше не активно или изменилось. Выберите навык наставника заново.',
      {
        membershipId:
          membershipId ??
          expectedMembership,
        skillId:
          skillId ?? expectedSkill,
        personId:
          personId ?? expectedPerson,
      }
    )
  }

  return membership
}

export async function revalidateAssignableMentorMembership({
  api,
  membershipId,
  expectedSkillId = null,
  expectedPersonId = null,
}) {
  const normalizedMembershipId =
    positiveNumber(membershipId)

  if (
    !normalizedMembershipId ||
    typeof api?.getSkillMembership !==
      'function'
  ) {
    throw new MentorMembershipEligibilityError(
      'Не удалось определить активное назначение наставника.',
      {
        membershipId:
          normalizedMembershipId,
        skillId:
          positiveNumber(
            expectedSkillId
          ),
        personId:
          positiveNumber(
            expectedPersonId
          ),
      }
    )
  }

  const response =
    await api.getSkillMembership(
      normalizedMembershipId
    )

  return assertAssignableMentorMembership(
    response?.data,
    {
      expectedMembershipId:
        normalizedMembershipId,
      expectedSkillId,
      expectedPersonId,
    }
  )
}

export async function revalidateAssignableMentorMembershipIds({
  api,
  membershipIds = [],
}) {
  const ids = [
    ...new Set(
      membershipIds
        .map(positiveNumber)
        .filter(Boolean)
    ),
  ]

  const memberships =
    await Promise.all(
      ids.map((membershipId) =>
        revalidateAssignableMentorMembership({
          api,
          membershipId,
        })
      )
    )

  return new Set(
    memberships.map((membership) =>
      Number(membership.id)
    )
  )
}

export function isReactivatableMentorMembership(membership) {
  return (
    Number(membership?.role) ===
      MENTOR_SKILL_ROLE &&
    Number(membership?.status) ===
      PAUSED_SKILL_MEMBERSHIP_STATUS &&
    !membership?.removedAtUtc
  )
}

export function findReactivatableMentorMembership(
  memberships = [],
  personId,
  skillId
) {
  return (
    memberships.find(
      (membership) =>
        Number(membership?.personId) === Number(personId) &&
        Number(membership?.skillId) === Number(skillId) &&
        isReactivatableMentorMembership(membership)
    ) ?? null
  )
}
