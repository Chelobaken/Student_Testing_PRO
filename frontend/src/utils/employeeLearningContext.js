import {
  listFromResponse,
  uniqueNumbers,
} from '@/utils/apiData'

import {
  LEARNING_CONTEXT_TTL_MS,
  REFERENCE_TTL_MS,
} from '@/utils/learningContextCache'

export const EMPLOYEE_TEAM_ROLE = 1
export const ACTIVE_TEAM_MEMBERSHIP_STATUS = 1
export const ACTIVE_MENTORING_ASSIGNMENT_STATUS = 1
export const ACTIVE_ENROLLMENT_STATUSES = Object.freeze([1, 2])

export function isActiveEmployeeTeamMembership(membership) {
  return (
    Number(membership?.role) === EMPLOYEE_TEAM_ROLE &&
    Number(membership?.status) === ACTIVE_TEAM_MEMBERSHIP_STATUS &&
    !membership?.removedAtUtc
  )
}

export function isActiveMentoringAssignment(assignment) {
  return (
    Number(assignment?.status) ===
    ACTIVE_MENTORING_ASSIGNMENT_STATUS
  )
}

export function isActiveMentoringEnrollment(enrollment) {
  return (
    !enrollment?.removedAtUtc &&
    ACTIVE_ENROLLMENT_STATUSES.includes(
      Number(enrollment?.status)
    )
  )
}

function uniqueEntitiesById(items = []) {
  const byId = new Map()

  for (const item of items) {
    const id = Number(item?.id)

    if (Number.isFinite(id) && id > 0) {
      byId.set(id, item)
    }
  }

  return [...byId.values()]
}

export function emptyEmployeeLearningContext() {
  return {
    memberships: [],
    teams: [],
    departments: [],
    assignments: [],
    enrollments: [],
    skillMemberships: [],
    skills: [],
  }
}

export async function loadEmployeeLearningContext({
  personId,
  membershipsApi,
  teamsApi,
  departmentsApi,
  mentoringApi,
  skillsApi,
  cache = null,
}) {
  const normalizedPersonId = Number(personId)

  if (
    !Number.isFinite(normalizedPersonId) ||
    normalizedPersonId <= 0
  ) {
    return emptyEmployeeLearningContext()
  }

  const load = () => fetchEmployeeLearningContext({
    normalizedPersonId,
    membershipsApi,
    teamsApi,
    departmentsApi,
    mentoringApi,
    skillsApi,
    cache,
  })

  return cache
    ? cache.load(`employee:context:${normalizedPersonId}`, load, {
        ttlMs: LEARNING_CONTEXT_TTL_MS,
      })
    : load()
}

async function fetchEmployeeLearningContext({
  normalizedPersonId,
  membershipsApi,
  teamsApi,
  departmentsApi,
  mentoringApi,
  skillsApi,
  cache,
}) {

  const membershipsResponse =
    await membershipsApi.getTeamMemberships({
      personId: normalizedPersonId,
      status: ACTIVE_TEAM_MEMBERSHIP_STATUS,
      activeOnly: true,
    })

  const memberships = listFromResponse(
    membershipsResponse
  ).filter(isActiveEmployeeTeamMembership)

  if (!memberships.length) {
    return emptyEmployeeLearningContext()
  }

  const teamIds = uniqueNumbers(
    memberships.map((membership) => membership.teamId)
  )

  const [
    teamResponses,
    teamAssignmentResponses,
    enrollmentResponses,
  ] = await Promise.all([
    Promise.all(
      teamIds.map(async (teamId) => {
        const fetchTeam = async () =>
          (await teamsApi.getById(teamId)).data

        return cache
          ? cache.load(`team:${teamId}`, fetchTeam, {
              ttlMs: REFERENCE_TTL_MS,
            })
          : fetchTeam()
      })
    ),
    Promise.all(
      teamIds.map((teamId) =>
        mentoringApi.getAssignments({
          teamId,
          status: ACTIVE_MENTORING_ASSIGNMENT_STATUS,
        })
      )
    ),
    Promise.all(
      memberships.map((membership) =>
        mentoringApi.getEnrollments({
          teamMembershipId: membership.id,
        })
      )
    ),
  ])

  const teams = uniqueEntitiesById(teamResponses)

  const teamAssignments = uniqueEntitiesById(
    teamAssignmentResponses
      .flatMap(listFromResponse)
      .filter(isActiveMentoringAssignment)
  )

  const enrollments = uniqueEntitiesById(
    enrollmentResponses
      .flatMap(listFromResponse)
      .filter(isActiveMentoringEnrollment)
  )

  const enrolledAssignmentIds = uniqueNumbers(
    enrollments.map(
      (enrollment) => enrollment.mentoringAssignmentId
    )
  )

  const knownAssignmentIds = new Set(
    uniqueNumbers(
      teamAssignments.map((assignment) => assignment.id)
    )
  )

  const missingEnrolledAssignmentIds =
    enrolledAssignmentIds.filter(
      (assignmentId) => !knownAssignmentIds.has(assignmentId)
    )

  const departmentIds = uniqueNumbers(
    teams.map((team) => team.departmentId)
  )

  const [
    departmentResponses,
    enrolledAssignmentResponses,
  ] = await Promise.all([
    Promise.all(
      departmentIds.map(async (departmentId) => {
        const fetchDepartment = async () =>
          (await departmentsApi.getById(departmentId)).data

        return cache
          ? cache.load(`department:${departmentId}`, fetchDepartment, {
              ttlMs: REFERENCE_TTL_MS,
            })
          : fetchDepartment()
      })
    ),
    Promise.all(
      missingEnrolledAssignmentIds.map(
        async (assignmentId) => {
          const response = await mentoringApi.getAssignment(
            assignmentId
          )

          return response.data
        }
      )
    ),
  ])

  const departments = uniqueEntitiesById(departmentResponses)

  const enrolledAssignments = uniqueEntitiesById(
    enrolledAssignmentResponses.filter(
      isActiveMentoringAssignment
    )
  )

  const assignments = uniqueEntitiesById([
    ...teamAssignments,
    ...enrolledAssignments,
  ])

  const skillMembershipIds = uniqueNumbers(
    assignments.map(
      (assignment) => assignment.skillMembershipId
    )
  )

  const skillMemberships = uniqueEntitiesById(
    await Promise.all(
      skillMembershipIds.map(
        async (membershipId) => {
          const fetchMembership =
            async () =>
              (
                await membershipsApi
                  .getSkillMembership(
                    membershipId
                  )
              ).data

          return cache
            ? cache.load(
                `skill-membership:${membershipId}`,
                fetchMembership,
                {
                  ttlMs:
                    REFERENCE_TTL_MS,
                }
              )
            : fetchMembership()
        }
      )
    )
  )

  const skillIds = uniqueNumbers(
    skillMemberships.map(
      (membership) => membership.skillId
    )
  )

  const skills = uniqueEntitiesById(
    await Promise.all(
      skillIds.map(async (skillId) => {
        const fetchSkill = async () =>
          (await skillsApi.getById(skillId)).data

        return cache
          ? cache.load(`skill:${skillId}`, fetchSkill, {
              ttlMs: REFERENCE_TTL_MS,
            })
          : fetchSkill()
      })
    )
  )

  return {
    memberships,
    teams,
    departments,
    assignments,
    enrollments,
    skillMemberships,
    skills,
  }
}
