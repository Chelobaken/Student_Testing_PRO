import {
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  createAssessmentWithAssignments,
  AssessmentCreationFlowError,
} from '@/utils/createAssessmentWithAssignments'

function params(overrides = {}) {
  return {
    createAssessment: vi.fn().mockResolvedValue({
      data: { id: 101 },
    }),
    createAssignment: vi
      .fn()
      .mockResolvedValue({
        data: { id: 201 },
      }),
    deleteAssessment: vi.fn().mockResolvedValue(),
    assessmentPayload: { title: 'Assessment' },
    assignmentIds: [11, 12, 13],
    assignmentPayload: (id) => ({
      mentoringAssignmentId: id,
    }),
    ...overrides,
  }
}

describe('assessment creation flow', () => {
  it('creates assignments sequentially after the assessment', async () => {
    const calls = []
    const options = params({
      createAssignment: vi.fn(
        async (_assessmentId, payload) => {
          calls.push(
            payload.mentoringAssignmentId
          )
          return { data: {} }
        }
      ),
    })

    const result =
      await createAssessmentWithAssignments(
        options
      )

    expect(calls).toEqual([11, 12, 13])
    expect(
      result.createdAssignmentCount
    ).toBe(3)
    expect(
      options.deleteAssessment
    ).not.toHaveBeenCalled()
  })

  it('rolls back the created assessment when an assignment fails', async () => {
    const failure = new Error(
      'assignment failed'
    )
    const createAssignment = vi
      .fn()
      .mockResolvedValueOnce({ data: {} })
      .mockRejectedValueOnce(failure)

    const options = params({
      createAssignment,
    })

    await expect(
      createAssessmentWithAssignments(options)
    ).rejects.toMatchObject({
      name: 'AssessmentCreationFlowError',
      assessmentId: 101,
      createdAssignmentCount: 1,
      rollbackSucceeded: true,
      cause: failure,
    })

    expect(createAssignment).toHaveBeenCalledTimes(
      2
    )
    expect(options.deleteAssessment).toHaveBeenCalledWith(
      101
    )
  })

  it('reports the assessment id when rollback also fails', async () => {
    const assignmentFailure = new Error(
      'assignment failed'
    )
    const rollbackFailure = new Error(
      'delete failed'
    )
    const options = params({
      createAssignment: vi
        .fn()
        .mockRejectedValue(
          assignmentFailure
        ),
      deleteAssessment: vi
        .fn()
        .mockRejectedValue(rollbackFailure),
    })

    let thrown
    try {
      await createAssessmentWithAssignments(options)
    } catch (error) {
      thrown = error
    }

    expect(thrown).toBeInstanceOf(
      AssessmentCreationFlowError
    )
    expect(thrown).toMatchObject({
      assessmentId: 101,
      createdAssignmentCount: 0,
      rollbackSucceeded: false,
      cause: assignmentFailure,
      rollbackError: rollbackFailure,
    })
  })
})
