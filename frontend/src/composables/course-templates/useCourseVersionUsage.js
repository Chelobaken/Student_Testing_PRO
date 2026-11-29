import { ref } from 'vue'

import {
  teamsApi,
  articlesApi,
  mentoringApi,
} from '@/api'

import { listFromResponse } from '@/utils/apiData'
import { createLatestRequestGuard } from '@/utils/latestRequest'
import {
  hidesAllArticles,
  employeeArticleSource,
} from '@/utils/courseVersionAccess'

const ACTIVE_MENTORING_ASSIGNMENT = 1

const assignmentStatusTitles = {
  1: 'активно',
  2: 'черновик',
  3: 'закрыто',
  4: 'приостановлено',
}

/**
 * Where course versions of the selected template are used: how many articles a
 * version has and which teams it is issued to through mentoring assignments
 * (MentoringAssignment.courseVersionId) of the selected mentor skill.
 *
 * usageByVersionId: versionId → { articleCount, teams: [text], emptyForTeams: [name] }.
 * emptyForTeams lists active teams that see no articles at all because the
 * issued version is empty and the team has no separately assigned articles.
 */
export function useCourseVersionUsage({ versions, selectedMembership }) {
  const usageByVersionId = ref(new Map())
  const request = createLatestRequestGuard()

  function usageOf(versionId) {
    return usageByVersionId.value.get(Number(versionId)) ?? null
  }

  async function loadUsage() {
    const requestId = request.begin()
    usageByVersionId.value = new Map()

    const versionList = versions.value ?? []
    const membershipId = Number(selectedMembership.value?.id ?? 0)

    if (!versionList.length) {
      return
    }

    try {
      const versionIds = new Set(versionList.map((version) => Number(version.id)))

      const [articleLists, assignmentsResponse] = await Promise.all([
        Promise.all(
          versionList.map((version) =>
            articlesApi.getAll({ courseVersionId: version.id }).catch(() => null)
          )
        ),
        membershipId
          ? mentoringApi.getAssignments({ skillMembershipId: membershipId }).catch(() => null)
          : Promise.resolve(null),
      ])

      const assignments = listFromResponse(assignmentsResponse)
        .filter((item) => versionIds.has(Number(item.courseVersionId)))

      const teamIds = [...new Set(assignments.map((item) => item.teamId).filter(Boolean))]

      const [teams, articleAssignmentLists] = await Promise.all([
        Promise.all(teamIds.map((id) => teamsApi.getById(id).catch(() => null))),
        Promise.all(
          assignments.map((item) =>
            mentoringApi
              .getArticleAssignments({ mentoringAssignmentId: item.id })
              .catch(() => null)
          )
        ),
      ])

      if (!request.isCurrent(requestId)) {
        return
      }

      const teamNames = new Map(
        teams
          .map((response) => response?.data)
          .filter(Boolean)
          .map((team) => [Number(team.id), team.name])
      )

      const articleCounts = new Map(
        versionList.map((version, index) => [
          Number(version.id),
          articleLists[index] ? listFromResponse(articleLists[index]).length : null,
        ])
      )

      const now = Date.now()
      const next = new Map()

      versionList.forEach((version) => {
        const versionId = Number(version.id)
        const articleCount = articleCounts.get(versionId)
        const issued = assignments
          .map((item, index) => ({ item, articleAssignments: listFromResponse(articleAssignmentLists[index]) }))
          .filter(({ item }) => Number(item.courseVersionId) === versionId)

        const teamTitle = (item) => teamNames.get(Number(item.teamId)) ?? `Команда ${item.teamId}`

        next.set(versionId, {
          articleCount,
          teams: issued.map(({ item, articleAssignments }) => {
            const status = Number(item.status) === ACTIVE_MENTORING_ASSIGNMENT
              ? ''
              : `, ${assignmentStatusTitles[item.status] ?? 'неактивно'}`
            const source = employeeArticleSource({
              courseVersionId: versionId,
              articleAssignments,
              versionArticleCount: articleCount,
              now,
            })
            const assigned = source.kind === 'assigned'
              ? `, назначено статей отдельно: ${source.count}`
              : ''

            return `${teamTitle(item)} (${item.planYear}/${Number(item.planYear) + 1}, ${item.period} сем.${status}${assigned})`
          }),
          emptyForTeams: issued
            .filter(({ item, articleAssignments }) =>
              Number(item.status) === ACTIVE_MENTORING_ASSIGNMENT &&
              hidesAllArticles(employeeArticleSource({
                courseVersionId: versionId,
                articleAssignments,
                versionArticleCount: articleCount,
                now,
              }))
            )
            .map(({ item }) => teamTitle(item)),
        })
      })

      usageByVersionId.value = next
    } catch {
      if (request.isCurrent(requestId)) {
        usageByVersionId.value = new Map()
      }
    }
  }

  function resetUsage() {
    request.invalidate()
    usageByVersionId.value = new Map()
  }

  return {
    usageByVersionId,
    usageOf,
    loadUsage,
    resetUsage,
  }
}
