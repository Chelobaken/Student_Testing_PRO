import { nextTick, ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('@/api', () => ({
  getApiErrorMessage: (_error, fallback) => fallback,
  teamsApi: { getById: vi.fn() },
  mentoringApi: {
    getAssignments: vi.fn(),
    getLoadTypes: vi.fn(),
  },
}))

import { teamsApi, mentoringApi } from '@/api'
import { useMentorWorkloadData } from '@/composables/mentor/useMentorWorkloadData'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((done, fail) => {
    resolve = done
    reject = fail
  })
  return { promise, resolve, reject }
}

function setup(memberships = [
  { id: 11, skillId: 7 },
  { id: 12, skillId: 7 },
]) {
  const skillMemberships = ref(memberships)
  const loadMentorSkills = vi.fn().mockResolvedValue(undefined)
  const authStore = {
    sessionEpoch: 1,
    userId: 100,
    personId: 200,
    activeWorkspaceRole: 'MENTOR',
    roles: ['MENTOR'],
    permissions: [],
  }

  const workload = useMentorWorkloadData({
    skillMemberships,
    loadMentorSkills,
    authStore,
  })

  return {
    ...workload,
    skillMemberships,
    loadMentorSkills,
    authStore,
  }
}

beforeEach(() => {
  vi.resetAllMocks()
  mentoringApi.getLoadTypes.mockResolvedValue({ data: [{ id: 3, name: 'Статьи' }] })
  mentoringApi.getAssignments.mockImplementation(async ({ skillMembershipId }) => ({
    data: [{
      id: skillMembershipId,
      skillMembershipId,
      teamId: 20,
      loadTypeId: 3,
      hoursPerWeek: 2,
    }],
  }))
  teamsApi.getById.mockResolvedValue({ data: { id: 20, name: 'КБ-23', code: 'КБ-23' } })
})

describe('useMentorWorkloadData', () => {
  it('loads both memberships for one skill and deduplicates team lookups', async () => {
    const workload = setup()
    try {
      await workload.initialize()

      expect(workload.loadMentorSkills).toHaveBeenCalledTimes(1)
      expect(mentoringApi.getLoadTypes).toHaveBeenCalledTimes(1)
      expect(mentoringApi.getAssignments).toHaveBeenCalledTimes(2)
      expect(mentoringApi.getAssignments).toHaveBeenCalledWith(
        {
          skillMembershipId: 11,
          level: 1,
          period: 1,
          planYear: workload.planYear.value,
        },
        expect.objectContaining({ signal: expect.any(AbortSignal) })
      )
      expect(mentoringApi.getAssignments).toHaveBeenCalledWith(
        {
          skillMembershipId: 12,
          level: 1,
          period: 1,
          planYear: workload.planYear.value,
        },
        expect.objectContaining({ signal: expect.any(AbortSignal) })
      )
      expect(teamsApi.getById).toHaveBeenCalledTimes(1)
      expect(teamsApi.getById).toHaveBeenCalledWith(
        20
      )
      expect(workload.assignments.value.map((item) => item.skillMembershipId)).toEqual([11, 12])
      expect(workload.assignments.value[0].teamName).toBe('КБ-23')
      expect(workload.loading.value).toBe(false)
    } finally {
      workload.dispose()
    }
  })

  it('reuses the same team reference across period refreshes', async () => {
    const workload = setup([{ id: 11, skillId: 7 }])

    try {
      await workload.initialize()

      expect(
        teamsApi.getById
      ).toHaveBeenCalledTimes(1)

      await workload.refreshAssignments()

      expect(
        teamsApi.getById
      ).toHaveBeenCalledTimes(1)
    } finally {
      workload.dispose()
    }
  })

  it('does not request assignments when the mentor has no memberships', async () => {
    const workload = setup([])
    try {
      await workload.initialize()
      expect(mentoringApi.getAssignments).not.toHaveBeenCalled()
      expect(teamsApi.getById).not.toHaveBeenCalled()
      expect(workload.assignments.value).toEqual([])
      expect(workload.loading.value).toBe(false)
    } finally {
      workload.dispose()
    }
  })

  it('does not overwrite the newer period with a late response from an older read', async () => {
    const workload = setup([{ id: 11, skillId: 7 }])
    try {
      await workload.initialize()
      const oldRead = deferred()
      mentoringApi.getAssignments
        .mockImplementationOnce(() => oldRead.promise)
        .mockResolvedValueOnce({ data: [{ id: 30, skillMembershipId: 11, teamId: 20 }] })
      teamsApi.getById.mockClear()

      const pendingOld = workload.refreshAssignments()
      workload.period.value = 2
      await nextTick() // period watcher starts the newer read
      await vi.waitFor(() => {
        expect(workload.assignments.value.map((item) => item.id)).toEqual([30])
      })

      oldRead.resolve({ data: [{ id: 10, skillMembershipId: 11, teamId: 20 }] })
      await pendingOld
      expect(workload.assignments.value.map((item) => item.id)).toEqual([30])
      expect(teamsApi.getById).toHaveBeenCalledTimes(0)
    } finally {
      workload.dispose()
    }
  })


  it('aborts the superseded period cascade without surfacing its error or clearing the current loader', async () => {
    const workload = setup([{ id: 11, skillId: 7 }])
    try {
      await workload.initialize()

      const oldRead = deferred()
      const configs = []
      mentoringApi.getAssignments
        .mockImplementationOnce((_params, config) => {
          configs.push(config)
          return oldRead.promise
        })
        .mockImplementationOnce((_params, config) => {
          configs.push(config)
          return Promise.resolve({
            data: [{ id: 30, skillMembershipId: 11, teamId: 20 }],
          })
        })

      const pendingOld = workload.refreshAssignments()
      workload.period.value = 2
      await nextTick()

      await vi.waitFor(() => {
        expect(configs).toHaveLength(2)
      })

      expect(configs[0].signal.aborted).toBe(true)
      expect(configs[1].signal.aborted).toBe(false)

      await vi.waitFor(() => {
        expect(workload.assignments.value.map((item) => item.id)).toEqual([30])
      })

      oldRead.reject(new Error('aborted stale read'))
      await pendingOld

      expect(workload.assignments.value.map((item) => item.id)).toEqual([30])
      expect(workload.notice.value.message).toBe('')
      expect(workload.loading.value).toBe(false)
    } finally {
      workload.dispose()
    }
  })

  it('keeps the last successful data visible when the next read fails', async () => {
    const workload = setup([{ id: 11, skillId: 7 }])
    try {
      await workload.initialize()
      mentoringApi.getAssignments.mockRejectedValueOnce(new Error('offline'))
      await workload.refreshAssignments()
      expect(workload.assignments.value.map((item) => item.id)).toEqual([11])
      expect(workload.notice.value).toEqual({
        type: 'danger',
        message: 'Не удалось загрузить назначенную нагрузку наставников.',
      })
      expect(workload.loading.value).toBe(false)
    } finally {
      workload.dispose()
    }
  })

  it('ignores a response from an unmounted workload screen', async () => {
    const workload = setup([{ id: 11, skillId: 7 }])
    await workload.initialize()
    const late = deferred()
    mentoringApi.getAssignments.mockReturnValueOnce(late.promise)
    const pending = workload.refreshAssignments()
    workload.dispose()
    late.resolve({ data: [{ id: 777, skillMembershipId: 11, teamId: 20 }] })
    await pending
    expect(workload.assignments.value.map((item) => item.id)).toEqual([11])
  })
})
