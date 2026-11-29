export function buildCourseTemplateListParams({
  skillId,
  isAdmin,
  currentPersonId,
  selectedMembership,
}) {
  const normalizedSkillId =
    Number(skillId)

  const authorPersonId = Number(
    isAdmin
      ? selectedMembership?.personId
      : currentPersonId
  )

  if (
    !normalizedSkillId ||
    !authorPersonId
  ) {
    return null
  }

  return {
    skillId: normalizedSkillId,
    authorPersonId,
  }
}

export function canCreateCourseTemplate({
  isAdmin,
}) {
  return !isAdmin
}
