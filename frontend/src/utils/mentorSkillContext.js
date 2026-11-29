import {
  listFromResponse,
  uniqueNumbers,
} from '@/utils/apiData'

import {
  LEARNING_CONTEXT_TTL_MS,
  REFERENCE_TTL_MS,
} from '@/utils/learningContextCache'

const MENTOR_ROLE = 1

export async function loadSkillCatalog(skillsApi, cache = null) {
  const load = async () => listFromResponse(await skillsApi.getAll())

  return cache
    ? cache.load('skills:catalog', load, {
        ttlMs: REFERENCE_TTL_MS,
      })
    : load()
}

/**
 * Shared read-only mentor context. Active eligibility is ALWAYS rechecked
 * against the backend by ensureSelectedMembershipActive() before mutations.
 */
export async function loadMentorSkillContext({
  authStore,
  membershipsApi,
  skillsApi,
  cache = null,
}) {
  const personId = authStore.personId
  const isAdmin = authStore.isAdminMode

  if (!isAdmin && !personId) {
    throw new Error(
      'Не удалось определить наставника по текущему профилю.'
    )
  }

  const load = async () => {
    const response = await membershipsApi.getSkillMemberships(
      isAdmin
        ? { activeOnly: true }
        : { personId, activeOnly: true }
    )

    const memberships = listFromResponse(response)
      .filter((item) => Number(item.role) === MENTOR_ROLE)
      .sort((left, right) => Number(left.id) - Number(right.id))

    const skillIds = uniqueNumbers(
      memberships.map((item) => item.skillId)
    )

    if (!skillIds.length) {
      return { memberships, skills: [] }
    }

    const allowed = new Set(skillIds)

    // The real API supports a single catalog request. Keep a getById
    // fallback for isolated component fixtures exposing only that endpoint.
    let skills
    if (typeof skillsApi.getAll === 'function') {
      skills = (await loadSkillCatalog(skillsApi, cache))
        .filter((item) => allowed.has(Number(item.id)))
    } else {
      skills = await Promise.all(
        skillIds.map(async (id) => {
          const fetchSkill = async () =>
            (await skillsApi.getById(id)).data

          return cache
            ? cache.load(`skill:${id}`, fetchSkill, {
                ttlMs: REFERENCE_TTL_MS,
              })
            : fetchSkill()
        })
      )
    }

    return {
      memberships,
      skills: skills
        .filter(Boolean)
        .sort((left, right) =>
          String(left.name ?? '').localeCompare(
            String(right.name ?? ''),
            'ru',
            { sensitivity: 'base' }
          )
        ),
    }
  }

  return cache
    ? cache.load(`mentor:context:${isAdmin ? 'admin' : personId}`, load, {
        ttlMs: LEARNING_CONTEXT_TTL_MS,
      })
    : load()
}
