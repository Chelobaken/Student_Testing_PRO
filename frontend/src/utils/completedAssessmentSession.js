import {
  sanitizeEmployeeSubmitResult,
} from '@/utils/resultContracts'

const STORAGE_PREFIX =
  'skill-check-completed:v1'

function storageKey(
  assessmentId,
  assignmentId
) {
  return (
    `${STORAGE_PREFIX}:` +
    `${Number(assessmentId)}:` +
    `${Number(assignmentId)}`
  )
}

function usableId(value) {
  const number = Number(value)

  return (
    Number.isFinite(number) &&
    number > 0
  )
}

export function readCompletedAssessmentSession(
  assessmentId,
  assignmentId
) {
  if (
    !usableId(assessmentId) ||
    !usableId(assignmentId)
  ) {
    return null
  }

  try {
    const raw =
      sessionStorage.getItem(
        storageKey(
          assessmentId,
          assignmentId
        )
      )

    if (!raw) {
      return null
    }

    const value = JSON.parse(raw)

    if (
      Number(value?.assessmentId) !==
        Number(assessmentId) ||
      Number(value?.assignmentId) !==
        Number(assignmentId) ||
      !value?.resultData
    ) {
      clearCompletedAssessmentSession(
        assessmentId,
        assignmentId
      )

      return null
    }

    const sanitized = {
      ...value,
      resultData:
        sanitizeEmployeeSubmitResult(
          value.resultData
        ),
    }

    try {
      sessionStorage.setItem(
        storageKey(
          assessmentId,
          assignmentId
        ),
        JSON.stringify(sanitized)
      )
    } catch {
      // Best-effort cleanup of legacy session payloads.
    }

    return sanitized
  } catch {
    clearCompletedAssessmentSession(
      assessmentId,
      assignmentId
    )

    return null
  }
}

export function saveCompletedAssessmentSession({
  assessmentId,
  assignmentId,
  attemptId = null,
  assessment = null,
  resultData,
}) {
  if (
    !usableId(assessmentId) ||
    !usableId(assignmentId) ||
    !resultData
  ) {
    return
  }

  try {
    sessionStorage.setItem(
      storageKey(
        assessmentId,
        assignmentId
      ),
      JSON.stringify({
        assessmentId: Number(assessmentId),
        assignmentId:
          Number(assignmentId),
        attemptId:
          usableId(attemptId)
            ? Number(attemptId)
            : null,
        assessment,
        resultData:
          sanitizeEmployeeSubmitResult(
            resultData
          ),
      })
    )
  } catch {
    // Storage can be unavailable in restricted browser modes.
  }
}

export function clearCompletedAssessmentSession(
  assessmentId,
  assignmentId
) {
  if (
    !usableId(assessmentId) ||
    !usableId(assignmentId)
  ) {
    return
  }

  try {
    sessionStorage.removeItem(
      storageKey(
        assessmentId,
        assignmentId
      )
    )
  } catch {
    // Storage can be unavailable in restricted browser modes.
  }
}
