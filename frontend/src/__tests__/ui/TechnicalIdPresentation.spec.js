// @vitest-environment node

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const readSource = (relativePath) =>
  readFileSync(resolve(process.cwd(), 'src', relativePath), 'utf8')

describe('technical IDs in ordinary UI', () => {
  it('uses semantic fallbacks instead of raw database ids in employee-facing views', () => {
    const files = [
      'views/skills/SkillsView.vue',
      'views/skills/SkillDetailsView.vue',
      'views/articles/SkillArticlesView.vue',
      'views/articles/ArticleDetailsView.vue',
      'views/assessments/AssessmentView.vue',
      'views/results/ResultsView.vue',
      'components/results/ResultAttemptCard.vue',
      'navigation/navigation.js',
    ]

    const combined = files.map((relativePath) => readSource(relativePath)).join('\n')

    expect(combined).not.toMatch(
      /(Навык|Статья|Ассессмент|Материал|Сотрудник|Команда|Департамент|Вопрос|Вариант) #\$\{/
    )
    expect(readSource('views/skills/SkillDetailsView.vue')).not.toContain('`ID ${skill.id')
  })

  it('keeps ordinary mentor UI semantic while explicit admin and recovery ids remain allowed elsewhere', () => {
    const files = [
      'components/mentor/ArticleEditorDrawer.vue',
      'components/mentor/ArticleMaterialsManager.vue',
      'views/mentor/MentorWorkloadView.vue',
      'views/mentor/CourseTemplatesView.vue',
      'views/mentor/ArticleManagementView.vue',
      'views/mentor/AssessmentEditorView.vue',
      'composables/mentor/useMentorWorkloadPresentation.js',
      'composables/mentor/useMentorTopicsData.js',
      'composables/articles/useArticleManagementData.js',
    ]

    const combined = files.map((relativePath) => readSource(relativePath)).join('\n')

    expect(combined).not.toMatch(
      /(Навык|Статья|Ассессмент|Материал|Команда|Тип нагрузки|Статус|назначение) #\$\{/
    )
  })
})
