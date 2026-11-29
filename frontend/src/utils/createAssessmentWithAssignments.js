export class AssessmentCreationFlowError extends Error {
  constructor({
    cause,
    assessmentId,
    createdAssignmentCount,
    rollbackSucceeded,
    rollbackError = null,
  }) {
    super(
      rollbackSucceeded
        ? 'Assessment assignment creation failed and the created assessment was rolled back.'
        : 'Assessment assignment creation failed and rollback also failed.'
    )

    this.name = 'AssessmentCreationFlowError'
    this.cause = cause
    this.assessmentId = assessmentId
    this.createdAssignmentCount =
      createdAssignmentCount
    this.rollbackSucceeded =
      rollbackSucceeded
    this.rollbackError = rollbackError
  }
}

export async function createAssessmentWithAssignments({
  createAssessment,
  createAssignment,
  deleteAssessment,
  assessmentPayload,
  assignmentIds,
  assignmentPayload,
}) {
  const assessmentResponse = await createAssessment(
    assessmentPayload
  )
  const assessment = assessmentResponse.data
  let createdAssignmentCount = 0

  try {
    for (const assignmentId of assignmentIds) {
      await createAssignment(
        assessment.id,
        assignmentPayload(assignmentId)
      )
      createdAssignmentCount += 1
    }

    return {
      assessment,
      createdAssignmentCount,
    }
  } catch (cause) {
    try {
      await deleteAssessment(assessment.id)
    } catch (rollbackError) {
      throw new AssessmentCreationFlowError({
        cause,
        assessmentId: assessment.id,
        createdAssignmentCount,
        rollbackSucceeded: false,
        rollbackError,
      })
    }

    throw new AssessmentCreationFlowError({
      cause,
      assessmentId: assessment.id,
      createdAssignmentCount,
      rollbackSucceeded: true,
    })
  }
}
