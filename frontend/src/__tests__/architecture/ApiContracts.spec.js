import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import http from '@/api/http'
import { coursesApi } from '@/api/courses.api'
import { departmentsApi } from '@/api/departments.api'
import { teamsApi } from '@/api/teams.api'
import { learningApi } from '@/api/learning.api'
import { articlesApi } from '@/api/articles.api'
import { questionsApi } from '@/api/questions.api'
import { membershipsApi } from '@/api/memberships.api'
import { resultsApi } from '@/api/results.api'
import { skillsApi } from '@/api/skills.api'
import { mentoringApi } from '@/api/mentoring.api'
import { assessmentsApi } from '@/api/assessments.api'
import { topicsApi } from '@/api/topics.api'
import { usersApi } from '@/api/users.api'
import { API_TIMEOUTS } from '@/api/timeouts'

vi.mock('@/api/http', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}))

describe('frontend API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('loads skill load types through the supported endpoint', async () => {
    http.get.mockResolvedValue({ data: [] })

    const params = {
      skillMembershipId: 17,
      mentoringLoadTypeId: 3,
    }

    await mentoringApi.getSkillLoadTypes(params)

    expect(http.get).toHaveBeenCalledWith(
      '/mentoring/skill-load-types',
      { params }
    )
  })

  it('adds a load type to a concrete skill membership', async () => {
    http.post.mockResolvedValue({ data: {} })

    const payload = {
      mentoringLoadTypeId: 3,
      hours: 36,
    }

    await mentoringApi.addLoadTypeToSkillMembership(
      17,
      payload
    )

    expect(http.post).toHaveBeenCalledWith(
      '/mentoring/skill-memberships/17/load-types',
      payload
    )
  })

  it('uploads article materials with the backend multipart field name', async () => {
    http.post.mockResolvedValue({ data: [] })

    const first = new File(['a'], 'a.txt', {
      type: 'text/plain',
    })
    const second = new File(['b'], 'b.txt', {
      type: 'text/plain',
    })

    await articlesApi.uploadMaterials(9, [
      first,
      second,
    ])

    expect(http.post).toHaveBeenCalledTimes(1)

    const [url, body, config] = http.post.mock.calls[0]

    expect(url).toBe('/articles/9/materials')
    expect(body).toBeInstanceOf(FormData)
    expect(body.getAll('files')).toEqual([
      first,
      second,
    ])
    expect(body.has('file')).toBe(false)
    expect(config).toEqual({
      timeout: API_TIMEOUTS.fileTransfer,
    })
  })

  it('updates a full skill membership through the supported endpoint', async () => {
    http.put.mockResolvedValue({ data: {} })

    const payload = {
      status: 1,
      notes: 'Возобновлено',
    }

    await membershipsApi.updateSkillMembership(44, payload)

    expect(http.put).toHaveBeenCalledWith(
      '/memberships/skills/memberships/44',
      payload
    )
  })


  it('sanitizes employee result data at the API boundary', async () => {
    http.get.mockResolvedValue({
      data: {
        attemptCount: 1,
        attempts: [
          {
            attemptId: 8,
            assessmentId: 9,
            stats: {
              total: 1,
              right: 1,
              percent: 100,
            },
            results: [
              {
                questionText: 'Вопрос',
                givenAnswer: 'Ответ',
                correctAnswer: 'Эталон',
                correct: true,
                questionPoints: 2,
                awardedPoints: 2,
                gradingStatus: 'correct',
                gradingNote: 'Скрыть',
              },
            ],
          },
        ],
      },
    })

    const response =
      await resultsApi.getEmployeeData({
        assessmentId: 9,
      })

    expect(http.get).toHaveBeenCalledWith(
      '/results/employee/data',
      {
        params: {
          assessmentId: 9,
        },
      }
    )

    expect(response.data.attempts[0]).toMatchObject({
      score: 2,
      maxScore: 2,
      scorePercent: 100,
    })

    expect(response.data.attempts[0].results).toEqual([
      {
        questionText: 'Вопрос',
        givenAnswer: 'Ответ',
      },
    ])
  })

  it('sanitizes the employee submit response at the API boundary', async () => {
    http.post.mockResolvedValue({
      data: {
        attemptId: 10,
        score: 1,
        correctCount: 1,
        totalCount: 1,
        details: [
          {
            questionText: '2 + 2?',
            givenAnswer: '4',
            correctAnswer: '4',
            correct: true,
          },
        ],
      },
    })

    const response =
      await learningApi.submitAttempt(
        10,
        {
          questionIds: [1],
        }
      )

    expect(http.post).toHaveBeenCalledWith(
      '/public/learning/attempts/10/submit',
      {
        questionIds: [1],
      },
      {
        timeout: API_TIMEOUTS.submitAttempt,
      }
    )

    expect(response.data.details).toEqual([
      {
        questionText: '2 + 2?',
        givenAnswer: '4',
      },
    ])
  })

  it('downloads employee materials without the short JSON timeout', async () => {
    http.get.mockResolvedValue({ data: new Blob() })

    await learningApi.downloadMaterial(5, 8)

    expect(http.get).toHaveBeenCalledWith(
      '/public/learning/articles/5/materials/8/download',
      {
        responseType: 'blob',
        timeout: API_TIMEOUTS.fileTransfer,
      }
    )
  })

  it('imports question files without the short JSON timeout', async () => {
    http.post.mockResolvedValue({ data: {} })

    const file = new File(['questions'], 'questions.xlsx')

    await questionsApi.importFile(file, {
      assessmentId: 7,
    })

    const [url, body, config] = http.post.mock.calls[0]

    expect(url).toBe('/questions/import')
    expect(body).toBeInstanceOf(FormData)
    expect(body.get('file')).toBe(file)
    expect(body.get('assessmentId')).toBe('7')
    expect(config).toEqual({
      timeout: API_TIMEOUTS.fileTransfer,
    })
  })

  it('publishes a course version with the required empty request body', async () => {
    http.put.mockResolvedValue({ data: {} })

    await coursesApi.publishVersion(73)

    expect(http.put).toHaveBeenCalledWith(
      '/courses/versions/73/publish',
      {}
    )
  })



  it('unpublishes a course version without a request body', async () => {
    http.put.mockResolvedValue({ data: {} })

    await coursesApi.unpublishVersion(74)

    expect(http.put).toHaveBeenCalledWith(
      '/courses/versions/74/unpublish'
    )
  })

  it('links a skill to a department without an unsupported request body', async () => {
    http.post.mockResolvedValue({})

    await departmentsApi.addSkill(8, 21)

    expect(http.post).toHaveBeenCalledWith(
      '/departments/8/skills/21'
    )
  })

  it('starts a public assessment attempt without an unsupported request body', async () => {
    http.post.mockResolvedValue({ data: {} })

    await learningApi.startAttempt(31)

    expect(http.post).toHaveBeenCalledWith(
      '/public/learning/assessment-assignments/31/attempts/start'
    )
  })

  it('sends role ids in the backend user roles request shape', async () => {
    http.put.mockResolvedValue({ data: {} })

    await usersApi.updateRoles(12, {
      roleIds: [2, 4],
    })

    expect(http.put).toHaveBeenCalledWith(
      '/users/12/roles',
      {
        roleIds: [2, 4],
      }
    )
  })

  it('sends membership status in the backend status request shape', async () => {
    http.put.mockResolvedValue({ data: {} })

    await membershipsApi.updateSkillMembershipStatus(
      44,
      { status: 2 }
    )

    expect(http.put).toHaveBeenCalledWith(
      '/memberships/skills/memberships/44/status',
      { status: 2 }
    )
  })

  it('replaces article assessments using the backend assessmentIds request shape', async () => {
    http.put.mockResolvedValue({ data: [] })

    await articlesApi.setAssessments(19, {
      assessmentIds: [3, 5],
    })

    expect(http.put).toHaveBeenCalledWith(
      '/articles/19/assessments',
      {
        assessmentIds: [3, 5],
      }
    )
  })

  it('deletes a assessment through the supported endpoint', async () => {
    http.delete.mockResolvedValue({})

    await assessmentsApi.delete(101)

    expect(http.delete).toHaveBeenCalledWith(
      '/assessments/101'
    )
  })

  it('forwards cancellation signals through view-owned results reads without changing query parameters', async () => {
    const signal = new AbortController().signal
    http.get.mockResolvedValue({ data: { attempts: [] } })

    await resultsApi.getEmployeeSkills({ signal })
    await resultsApi.getMentorSkills({ signal })
    await resultsApi.getMentorArticles(11, { signal })
    await resultsApi.getMentorAssessments(12, { signal })
    await resultsApi.getMentorTeams(13, { signal })
    await resultsApi.getMentorEmployees(14, { signal })
    await resultsApi.getMentorData({ employeeId: 15 }, { signal })
    await resultsApi.getEmployeeData({ skillId: 16 }, { signal })
    await articlesApi.getAll({ skillId: 17 }, { signal })
    await articlesApi.getAssessments(18, { signal })
    await skillsApi.getAll({ signal })

    expect(http.get.mock.calls).toEqual([
      ['/results/employee/skills', { signal }],
      ['/results/mentor/skills', { signal }],
      ['/results/mentor/articles', { signal, params: { skillId: 11 } }],
      ['/results/mentor/assessments', { signal, params: { articleId: 12 } }],
      ['/results/mentor/teams', { signal, params: { assessmentId: 13 } }],
      ['/results/mentor/employees', { signal, params: { teamId: 14 } }],
      ['/results/mentor/data', { signal, params: { employeeId: 15 } }],
      ['/results/employee/data', { signal, params: { skillId: 16 } }],
      ['/articles', { signal, params: { skillId: 17 } }],
      ['/articles/18/assessments', { signal }],
      ['/skills', { signal }],
    ])
  })

  it('forwards abort signals through context-dependent read wrappers', async () => {
    http.get.mockResolvedValue({ data: [] })
    const controller = new AbortController()
    const config = { signal: controller.signal }

    await topicsApi.getAll({ skillMembershipId: 10 }, config)
    await topicsApi.getOne(7, config)
    await assessmentsApi.getAll({ skillId: 20 }, config)
    await mentoringApi.getAssignments({ period: 2 }, config)
    await teamsApi.getById(30, config)

    expect(http.get).toHaveBeenCalledWith(
      '/topics',
      {
        signal: controller.signal,
        params: { skillMembershipId: 10 },
      }
    )
    expect(http.get).toHaveBeenCalledWith(
      '/topics/7',
      config
    )
    expect(http.get).toHaveBeenCalledWith(
      '/assessments',
      {
        signal: controller.signal,
        params: { skillId: 20 },
      }
    )
    expect(http.get).toHaveBeenCalledWith(
      '/mentoring/assignments',
      {
        signal: controller.signal,
        params: { period: 2 },
      }
    )
    expect(http.get).toHaveBeenCalledWith(
      '/teams/30',
      config
    )
  })

})
