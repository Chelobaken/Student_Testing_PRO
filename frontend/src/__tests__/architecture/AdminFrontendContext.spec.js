import {
  readFileSync,
} from 'node:fs'
import { resolve } from 'node:path'


import {
  describe,
  expect,
  it,
} from 'vitest'

function source(relativePath) {
  return readFileSync(
    resolve(process.cwd(), 'src', relativePath),
    'utf8'
  )
}

describe('admin frontend context', () => {
  it('loads all active mentor memberships for admin mentor screens', () => {
    const composable = source('composables/mentor/useMentorSkills.js')

    const loader = source('utils/mentorSkillContext.js')

    expect(loader)
      .toContain('authStore.isAdminMode')

    expect(loader)
      .toContain('activeOnly: true')

    expect(composable)
      .toContain('наставник #')
  })

  it('uses admin-capable APIs for the admin results context', () => {
    const resultsView = source('views/results/ResultsView.vue')
    const resultsContext = source('composables/results/useResultsContextOptions.js')

    expect(resultsView)
      .toContain('useResultsContextOptions')

    expect(resultsContext)
      .toContain('skillsApi.getAll({ signal })')

    expect(resultsContext)
      .toContain('articlesApi.getAll({')

    expect(resultsContext)
      .toContain('articlesApi.getAssessments(')
  })

  it('shows all skills to admin regardless of admin person binding', () => {
    const skillsView = source('views/skills/SkillsView.vue')

    expect(skillsView)
      .toContain('if (authStore.isAdminMode)')

    expect(skillsView)
      .toContain('loadSkillCatalog(skillsApi, cache)')
  })

  it('keeps the personal mentor profile tab tied to the MENTOR role', () => {
    const profileView = source('views/ProfileView.vue')
    const profileContext = source('composables/profile/useProfileContext.js')

    expect(profileView)
      .toContain('v-if="authStore.isMentor"')

    expect(profileContext)
      .toContain('if (authStore.isMentor)')

    expect(profileContext)
      .not.toContain('authStore.isMentor || authStore.isAdmin')
  })
})
