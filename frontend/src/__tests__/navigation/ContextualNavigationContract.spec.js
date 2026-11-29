// @vitest-environment node

import {
  readFileSync,
  readdirSync,
} from 'node:fs'
import {
  resolve,
} from 'node:path'

import {
  describe,
  expect,
  it,
} from 'vitest'

function readView(relativePath) {
  return readFileSync(
    resolve(
      process.cwd(),
      'src/views',
      relativePath
    ),
    'utf8'
  )
}

function readAllViews(directory) {
  return readdirSync(directory, {
    withFileTypes: true,
  }).flatMap((entry) => {
    const path = resolve(
      directory,
      entry.name
    )

    if (entry.isDirectory()) {
      return readAllViews(path)
    }

    return entry.name.endsWith('.vue')
      ? [readFileSync(path, 'utf8')]
      : []
  })
}

const skillDetails = readView(
  'skills/SkillDetailsView.vue'
)
const skillArticles = readView(
  'articles/SkillArticlesView.vue'
)
const articleDetails = readView(
  'articles/ArticleDetailsView.vue'
)
const assessmentView = readView(
  'assessments/AssessmentView.vue'
)
const notFoundView = readView(
  'NotFoundView.vue'
)
const forbiddenView = readView(
  'ForbiddenView.vue'
)
const mentorWorkload = readView(
  'mentor/MentorWorkloadView.vue'
)

describe('contextual navigation responsibility', () => {
  it('does not keep nondeterministic browser-back actions in application views', () => {
    const views = readAllViews(
      resolve(
        process.cwd(),
        'src/views'
      )
    )

    for (const view of views) {
      expect(view).not.toContain('router.back()')
      expect(view).not.toContain('$router.back()')
      expect(view).not.toContain('history.back()')
    }
  })

  it('leaves employee hierarchy navigation to breadcrumbs', () => {
    expect(skillDetails).not.toContain('К навыкам')
    expect(skillDetails).not.toContain('Вернуться к списку')
    expect(skillArticles).not.toContain('К навыку')
    expect(articleDetails).not.toContain('К списку статей')
    expect(assessmentView).not.toContain('@click="goBack"')
    expect(assessmentView).not.toContain('function goBack')
    expect(assessmentView).not.toContain('useRouter')
  })

  it('keeps useful actions tied to the current entity', () => {
    expect(skillDetails).toContain('employeeArticlesRoute')
    expect(skillDetails).toContain('mentorArticlesRoute')
    expect(skillDetails).toContain(':to="mentorTopicsRoute"')

    expect(skillArticles).toContain('@click="loadArticles"')
    expect(articleDetails).toContain('@click="loadArticle"')
    expect(articleDetails).toContain(':to="assessmentRoute(assessmentItem)"')
    expect(assessmentView).toContain('@click="requestSubmit"')
    expect(mentorWorkload).toContain('workloadArticleRoute')
    expect(mentorWorkload).toContain('skillRoute(team)')
  })

  it('keeps explicit safe exits on error pages', () => {
    expect(notFoundView).toContain(':to="primaryRoute"')
    expect(forbiddenView).toContain(':to="{ name: \'home\' }"')
    expect(forbiddenView).toContain(':to="{ name: \'profile\' }"')
  })
})
