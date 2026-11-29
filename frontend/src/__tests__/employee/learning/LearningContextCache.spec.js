import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'

import {
  createLearningContextCache,
  getSharedLearningContextCache,
  invalidateAllLearningContextCaches,
  invalidateLearningContextCache,
} from '@/utils/learningContextCache'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function auth({ userId = 1, personId = 7, activeWorkspaceRole = 'EMPLOYEE' } = {}) {
  return {
    sessionEpoch: 8,
    userId,
    personId,
    activeWorkspaceRole,
  }
}

describe('shared learning context cache', () => {
  beforeEach(() => {
    vi.useRealTimers()
    invalidateAllLearningContextCaches()
  })

  it('deduplicates in-flight loads and reuses only unexpired snapshots', async () => {
    const cache = createLearningContextCache()
    const waiting = deferred()
    const loader = vi.fn(() => waiting.promise)

    const first = cache.load('employee:7', loader, { ttlMs: 1000 })
    const second = cache.load('employee:7', loader, { ttlMs: 1000 })
    expect(first).toBe(second)

    waiting.resolve({ skills: [1] })
    expect(await second).toEqual({ skills: [1] })
    expect(loader).toHaveBeenCalledTimes(1)
    expect(await cache.load('employee:7', loader)).toEqual({ skills: [1] })
    expect(loader).toHaveBeenCalledTimes(1)

    vi.useFakeTimers()
    await vi.advanceTimersByTimeAsync(1001)
    expect(await cache.load('employee:7', () => ({ skills: [2] })))
      .toEqual({ skills: [2] })
    cache.invalidate()
  })

  it('does not retain failed loads and rejects a result after invalidation', async () => {
    const cache = createLearningContextCache()
    const failing = vi.fn().mockRejectedValueOnce(new Error('offline'))
      .mockResolvedValueOnce('recovered')

    await expect(cache.load('f', failing)).rejects.toThrow('offline')
    expect(await cache.load('f', failing)).toBe('recovered')
    expect(failing).toHaveBeenCalledTimes(2)

    const pending = deferred()
    const stale = cache.load('stale', () => pending.promise)
    await Promise.resolve()
    cache.invalidate()
    pending.resolve('old account')
    await expect(stale).rejects.toMatchObject({
      code: 'LEARNING_CONTEXT_STALE',
    })
  })

  it('isolates user, person, workspace and session changes', async () => {
    const identity = auth()
    const oldCache = getSharedLearningContextCache(identity)
    const pending = deferred()
    const oldRequest = oldCache.load('employee:7', () => pending.promise)
    await Promise.resolve()

    identity.activeWorkspaceRole = 'MENTOR'
    const mentorCache = getSharedLearningContextCache(identity)
    expect(mentorCache).not.toBe(oldCache)
    pending.resolve('private employee data')
    await expect(oldRequest).rejects.toMatchObject({
      code: 'LEARNING_CONTEXT_STALE',
    })
    expect(await mentorCache.load('mentor:7', () => 'mentor data'))
      .toBe('mentor data')

    identity.personId = 8
    const newPersonCache = getSharedLearningContextCache(identity)
    expect(newPersonCache).not.toBe(mentorCache)

    identity.userId = 2
    const otherAccountCache = getSharedLearningContextCache(identity)
    expect(otherAccountCache).not.toBe(newPersonCache)

    identity.sessionEpoch += 1
    expect(getSharedLearningContextCache(identity))
      .not.toBe(otherAccountCache)

    invalidateLearningContextCache(identity)
    expect(getSharedLearningContextCache(identity))
      .not.toBe(otherAccountCache)
  })

  it('removes cached data after a successful domain mutation', async () => {
    const identity = auth()
    const previous = getSharedLearningContextCache(identity)
    await previous.load('skills:catalog', () => ['before'])

    invalidateAllLearningContextCaches()
    const current = getSharedLearningContextCache(identity)
    expect(current).not.toBe(previous)
    await expect(previous.load('skills:catalog', () => ['stale']))
      .rejects.toMatchObject({ code: 'LEARNING_CONTEXT_STALE' })
    expect(await current.load('skills:catalog', () => ['after']))
      .toEqual(['after'])
  })
})
