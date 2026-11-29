// @vitest-environment node

import {
  readFileSync,
} from 'node:fs'

import {
  resolve,
} from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

function source(relativePath) {
  return readFileSync(
    resolve(
      process.cwd(),
      'src',
      relativePath
    ),
    'utf8'
  )
}

describe('request lifecycle contract', () => {
  it('keeps high-churn question reads abortable', () => {
    const list = source(
      'composables/questions/useQuestionsList.js'
    )
    const topics = source(
      'composables/questions/useQuestionTopicContext.js'
    )
    const options = source(
      'composables/questions/useQuestionOptions.js'
    )

    for (const file of [
      list,
      topics,
      options,
    ]) {
      expect(file).toContain(
        'createAbortableRequestGuard'
      )
      expect(file).toContain(
        '{ signal }'
      )
      expect(file).toContain(
        '.invalidate()'
      )
    }
  })

  it('keeps AssessmentEditor context transport abortable while shared team references remain single-flight', () => {
    const editor = source(
      'views/mentor/AssessmentEditorView.vue'
    )

    expect(editor).toContain(
      'createAbortableRequestGuard'
    )
    expect(editor).toContain(
      'topicsApi.getAll('
    )
    expect(editor).toContain(
      'mentoringApi.getAssignments('
    )
    expect(editor).toContain(
      '{ signal }'
    )
    expect(editor).toContain(
      'getSharedLearningContextCache'
    )
    expect(editor).toContain(
      '`team:${teamId}`'
    )

    /*
     * Shared cache loaders are deliberately not bound to a single view's
     * AbortSignal: aborting one consumer must not cancel another consumer's
     * single-flight reference request.
     */
    expect(editor).not.toContain(
      'teamsApi.getById(teamId, { signal })'
    )
  })

  it('aborts superseded route-owned detail reads', () => {
    const skill = source(
      'views/skills/SkillDetailsView.vue'
    )
    const article = source(
      'views/articles/ArticleDetailsView.vue'
    )
    const skillArticles = source(
      'views/articles/SkillArticlesView.vue'
    )

    for (const view of [
      skill,
      article,
      skillArticles,
    ]) {
      expect(view).toContain(
        'createAbortableRequestGuard'
      )
      expect(view).toContain(
        '{ signal }'
      )
      expect(view).toContain(
        '.invalidate()'
      )
    }
  })

  it('forwards request config through public learning detail reads', () => {
    const learning = source(
      'api/learning.api.js'
    )

    expect(learning).toContain(
      'getSkill(skillId, config = {})'
    )
    expect(learning).toContain(
      'getSkillArticles(skillId, config = {})'
    )
    expect(learning).toContain(
      'getArticle(articleId, config = {})'
    )
    expect(learning).toContain(
      'getArticleMaterials(articleId, config = {})'
    )
    expect(learning).toContain(
      'getArticleAssessments(articleId, config = {})'
    )
  })

  it('reuses security-scoped references in workload and employee context', () => {
    const workload = source(
      'composables/mentor/useMentorWorkloadData.js'
    )
    const employee = source(
      'utils/employeeLearningContext.js'
    )

    expect(workload).toContain(
      'getSharedLearningContextCache'
    )
    expect(workload).toContain(
      '`team:${teamId}`'
    )
    expect(workload).not.toContain(
      'teamsApi.getById(teamId, { signal })'
    )

    expect(employee).toContain(
      '`skill-membership:${membershipId}`'
    )
    expect(employee).toContain(
      'REFERENCE_TTL_MS'
    )
  })

  it('does not repeat /auth/me when Profile mounts normally', () => {
    const profileContext = source(
      'composables/profile/useProfileContext.js'
    )

    expect(profileContext).toContain(
      'authStore.refreshIdentity()'
    )
    expect(profileContext).not.toContain(
      'authStore.loadCurrentUser()'
    )
  })

  it('keeps read API methods ready to forward request config', () => {
    const skills = source(
      'api/skills.api.js'
    )
    const departments = source(
      'api/departments.api.js'
    )
    const memberships = source(
      'api/memberships.api.js'
    )
    const mentoring = source(
      'api/mentoring.api.js'
    )
    const questions = source(
      'api/questions.api.js'
    )

    expect(skills).toContain(
      'getById(skillId, config = {})'
    )
    expect(departments).toContain(
      'getById(departmentId, config = {})'
    )
    expect(memberships).toContain(
      'getSkillMembership(membershipId, config = {})'
    )
    expect(mentoring).toContain(
      'getEnrollments(params = {}, config = {})'
    )
    expect(questions).toContain(
      'getAll(params = {}, config = {})'
    )
  })
})
