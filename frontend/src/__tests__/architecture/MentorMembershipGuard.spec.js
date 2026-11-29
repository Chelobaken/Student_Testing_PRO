import {
  readFileSync,
} from 'node:fs'
import { resolve } from 'node:path'


import {
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  assertAssignableMentorMembership,
  revalidateAssignableMentorMembership,
  revalidateAssignableMentorMembershipIds,
  MentorMembershipEligibilityError,
} from '@/utils/mentorMembershipEligibility'

function membership(overrides = {}) {
  return {
    id: 10,
    personId: 20,
    skillId: 30,
    role: 1,
    status: 1,
    removedAtUtc: null,
    ...overrides,
  }
}

function source(relativePath) {
  return readFileSync(
    resolve(process.cwd(), 'src', relativePath),
    'utf8'
  )
}

describe('mentor membership mutation guard', () => {
  it('accepts only the expected active mentor membership context', () => {
    const active = membership()

    expect(
      assertAssignableMentorMembership(
        active,
        {
          expectedMembershipId: 10,
          expectedPersonId: 20,
          expectedSkillId: 30,
        }
      )
    ).toBe(active)

    for (const stale of [
      membership({ status: 2 }),
      membership({ removedAtUtc: '2026-09-20T10:00:00Z' }),
      membership({ role: 2 }),
      membership({ skillId: 31 }),
      membership({ personId: 21 }),
    ]) {
      expect(() =>
        assertAssignableMentorMembership(
          stale,
          {
            expectedMembershipId: 10,
            expectedPersonId: 20,
            expectedSkillId: 30,
          }
        )
      ).toThrow(MentorMembershipEligibilityError)
    }
  })

  it('revalidates a membership from the API immediately before mutation', async () => {
    const api = {
      getSkillMembership: vi.fn()
        .mockResolvedValue({
          data: membership(),
        }),
    }

    const result =
      await revalidateAssignableMentorMembership({
        api,
        membershipId: 10,
        expectedSkillId: 30,
        expectedPersonId: 20,
      })

    expect(api.getSkillMembership)
      .toHaveBeenCalledWith(10)
    expect(result.id).toBe(10)
  })

  it('deduplicates memberships when revalidating a batch', async () => {
    const api = {
      getSkillMembership: vi.fn()
        .mockImplementation(
          async (membershipId) => ({
            data: membership({
              id: membershipId,
            }),
          })
        ),
    }

    const ids =
      await revalidateAssignableMentorMembershipIds({
        api,
        membershipIds: [10, 10, 11],
      })

    expect([...ids]).toEqual([10, 11])
    expect(api.getSkillMembership)
      .toHaveBeenCalledTimes(2)
  })

  it('guards mentor mutation views instead of trusting load-time state', () => {
    const topicLibraryView = source('views/mentor/TopicLibraryView.vue')
    const topicMutations = source('composables/mentor/useMentorTopicMutations.js')

    expect(topicLibraryView).toContain('useMentorTopicMutations')
    expect(topicLibraryView).toContain('ensureSelectedMembershipActive,')
    expect(topicMutations).toContain(
      'await ensureSelectedMembershipActive()'
    )

    const articleManagementView = source('views/mentor/ArticleManagementView.vue')
    const articleSaveFlow = source('composables/articles/useArticleSaveFlow.js')
    const articleMaterials = source('composables/articles/useArticleMaterials.js')
    const articleDelete = source('composables/articles/useArticleDelete.js')

    expect(articleManagementView).toContain(
      'ensureSelectedMembershipActive,'
    )
    expect(articleManagementView).toContain(
      'useArticleSaveFlow'
    )
    expect(articleManagementView).toContain(
      'useArticleMaterials'
    )
    expect(articleManagementView).toContain(
      'useArticleDelete'
    )
    expect(articleSaveFlow).toContain(
      'await ensureSelectedMembershipActive()'
    )
    expect(articleMaterials).toContain(
      'await ensureSelectedMembershipActive()'
    )
    expect(articleDelete).toContain(
      'await ensureSelectedMembershipActive()'
    )

    const courseTemplatesView = source('views/mentor/CourseTemplatesView.vue')
    const courseTemplateMutations = source('composables/course-templates/useCourseTemplateMutations.js')

    expect(courseTemplatesView).toContain(
      'ensureSelectedMembershipActive,'
    )
    expect(courseTemplatesView).toContain(
      'useCourseTemplateMutations'
    )
    expect(courseTemplateMutations).toContain(
      'await ensureSelectedMembershipActive()'
    )

    const questionsView = source('views/mentor/QuestionsView.vue')
    const questionMutations = source('composables/questions/useQuestionMutations.js')

    expect(questionsView).toContain(
      'ensureSelectedMembershipActive,'
    )
    expect(questionsView).toContain(
      'useQuestionMutations'
    )
    expect(questionMutations).toContain(
      'await ensureSelectedMembershipActive()'
    )

    const assessmentEditor = source('views/mentor/AssessmentEditorView.vue')
    const assessmentEditorSaveFlow = source('composables/assessments/useAssessmentEditorSaveFlow.js')

    expect(assessmentEditor).toContain(
      'ensureSelectedMembershipActive,'
    )
    expect(assessmentEditor).toContain(
      'useAssessmentEditorSaveFlow'
    )
    expect(assessmentEditorSaveFlow).toContain(
      'await ensureSelectedMembershipActive()'
    )

    const workload = source('views/mentor/MentorWorkloadView.vue')

    expect(workload)
      .not.toContain('createAssignment(')
    expect(workload)
      .not.toContain('updateAssignment(')
    expect(workload)
      .not.toContain('createArticleAssignment(')
    expect(workload)
      .not.toContain('updateArticleAssignmentStatus(')

    const adminMentoringAssignments = source('views/admin/MentoringAssignmentsView.vue')
    const adminMentoringAssignmentMutations = source('composables/admin/mentoring-assignments/useAdminMentoringAssignmentMutations.js')

    expect(adminMentoringAssignments).toContain(
      'useAdminMentoringAssignmentMutations'
    )
    expect(adminMentoringAssignmentMutations).toContain(
      'revalidateAssignableMentorMembershipIds'
    )
  })
})
