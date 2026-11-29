import {
  describe,
  expect,
  it,
} from 'vitest'

import {
  sanitizeEmployeeAttempt,
  sanitizeEmployeeResultData,
  sanitizeEmployeeSubmitResult,
} from '@/utils/resultContracts'

function rawAttempt() {
  return {
    attemptId: 101,
    assessmentId: 7,
    assessmentName: 'Контрольная',
    employeeId: 55,
    employeeName: 'Иван Иванов',
    attemptOrdinal: 1,
    completedAt:
      '2026-09-20T12:00:00Z',
    stats: {
      total: 2,
      right: 0,
      percent: 0,
    },
    results: [
      {
        questionText: 'Вопрос 1',
        givenAnswer: 'Ответ 1',
        correctAnswer: 'Эталон 1',
        correct: false,
        questionPoints: 10,
        awardedPoints: 7,
        gradingStatus: 'partial',
        gradingNote: 'Скрытая заметка',
      },
      {
        questionText: 'Вопрос 2',
        givenAnswer: 'Ответ 2',
        correctAnswer: 'Эталон 2',
        correct: false,
        questionPoints: 10,
        awardedPoints: 3,
        gradingStatus: 'partial',
        gradingNote: 'Ещё одна заметка',
      },
    ],
  }
}

describe('employee result contracts', () => {
  it('converts per-question grading data into an aggregate score before stripping restricted fields', () => {
    const sanitized =
      sanitizeEmployeeAttempt(
        rawAttempt()
      )

    expect(sanitized).toMatchObject({
      attemptId: 101,
      assessmentId: 7,
      assessmentName: 'Контрольная',
      attemptOrdinal: 1,
      score: 10,
      maxScore: 20,
      scorePercent: 50,
    })

    expect(sanitized).not.toHaveProperty(
      'employeeId'
    )
    expect(sanitized).not.toHaveProperty(
      'employeeName'
    )

    expect(sanitized.results).toEqual([
      {
        questionText: 'Вопрос 1',
        givenAnswer: 'Ответ 1',
      },
      {
        questionText: 'Вопрос 2',
        givenAnswer: 'Ответ 2',
      },
    ])
  })

  it('whitelists the employee result payload instead of forwarding mentor-only metadata', () => {
    const sanitized =
      sanitizeEmployeeResultData({
        stats: {
          total: 2,
          right: 0,
          percent: 0,
          hiddenMetric: 123,
        },
        selectedAssessmentName: 'Контрольная',
        selectedTeamName: 'Команда 1',
        selectedEmployeeName: 'Другой сотрудник',
        attemptCount: 1,
        internalFlag: true,
        attempts: [rawAttempt()],
      })

    expect(sanitized).toHaveProperty(
      'selectedAssessmentName',
      'Контрольная'
    )
    expect(sanitized).not.toHaveProperty(
      'selectedTeamName'
    )
    expect(sanitized).not.toHaveProperty(
      'selectedEmployeeName'
    )
    expect(sanitized).not.toHaveProperty(
      'internalFlag'
    )
    expect(sanitized.stats).not.toHaveProperty(
      'hiddenMetric'
    )
  })

  it('strips correctness from the immediate submit response', () => {
    const sanitized =
      sanitizeEmployeeSubmitResult({
        attemptId: 77,
        score: 5,
        correctCount: 1,
        totalCount: 2,
        internalFlag: 'remove-me',
        details: [
          {
            questionText: '2 + 2?',
            givenAnswer: '4',
            correctAnswer: '4',
            correct: true,
            questionPoints: 2,
            awardedPoints: 2,
            gradingStatus: 'correct',
            gradingNote: 'Не показывать',
          },
        ],
      })

    expect(sanitized).toEqual({
      attemptId: 77,
      score: 5,
      correctCount: 1,
      totalCount: 2,
      pendingReviewCount: 0,
      details: [
        {
          questionText: '2 + 2?',
          givenAnswer: '4',
        },
      ],
    })
  })
})
