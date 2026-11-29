import {
  attemptScoreSummary,
} from '@/utils/resultScoring'

function safeStats(stats) {
  return {
    total: stats?.total ?? 0,
    right: stats?.right ?? 0,
    percent: stats?.percent ?? 0,
  }
}

const PENDING_REVIEW_STATUSES = new Set([
  'ai_pending',
  'needs_mentor',
])

function optionalText(value) {
  const text = typeof value === 'string' ? value.trim() : ''
  return text || undefined
}

function safeEmployeeResultItem(item) {
  return {
    questionText:
      item?.questionText ?? '',
    givenAnswer:
      item?.givenAnswer ?? '',
    // Ответ ещё проверяют ИИ или наставник — баллы могут измениться.
    reviewPending:
      PENDING_REVIEW_STATUSES.has(item?.reviewStatus) || undefined,
    // Комментарии к ответу самого сотрудника: что упущено. Правильный ответ не раскрывают.
    aiFeedback:
      optionalText(item?.aiFeedback),
    mentorComment:
      optionalText(item?.mentorComment),
  }
}

export function sanitizeEmployeeAttempt(attempt) {
  const source = attempt ?? {}
  const score = attemptScoreSummary(source)

  return {
    attemptId:
      source.attemptId ?? null,
    assessmentId:
      source.assessmentId ?? null,
    assessmentName:
      source.assessmentName ?? '',
    attemptOrdinal:
      source.attemptOrdinal ?? null,
    completedAt:
      source.completedAt ?? null,
    stats: safeStats(source.stats),

    // T3-FE needs weighted scoring, but employee components do not need
    // per-question correctness/points. Calculate the aggregate once at
    // the boundary and then discard the sensitive detail fields.
    score: score.score,
    maxScore: score.maxScore,
    scorePercent: score.percent,

    results: Array.isArray(source.results)
      ? source.results.map(
          safeEmployeeResultItem
        )
      : [],
  }
}

export function sanitizeEmployeeResultData(data) {
  const source = data ?? {}

  return {
    stats: safeStats(source.stats),
    selectedAssessmentName:
      source.selectedAssessmentName ?? null,
    attemptCount:
      source.attemptCount ??
      (Array.isArray(source.attempts)
        ? source.attempts.length
        : 0),
    attempts: Array.isArray(
      source.attempts
    )
      ? source.attempts.map(
          sanitizeEmployeeAttempt
        )
      : [],
  }
}

function safeEmployeeSubmitDetail(detail) {
  return {
    questionText:
      detail?.questionText ?? '',
    givenAnswer:
      detail?.givenAnswer ?? '',
    reviewPending:
      detail?.pendingReview === true || undefined,
  }
}

export function sanitizeEmployeeSubmitResult(data) {
  const source = data ?? {}

  return {
    attemptId:
      source.attemptId ?? null,
    score:
      source.score ?? 0,
    correctCount:
      source.correctCount ?? 0,
    totalCount:
      source.totalCount ?? 0,
    pendingReviewCount:
      source.pendingReviewCount ?? 0,
    details: Array.isArray(
      source.details
    )
      ? source.details.map(
          safeEmployeeSubmitDetail
        )
      : [],
  }
}
