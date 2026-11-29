import { reactive, ref } from 'vue'
import { describe, expect, it, vi } from 'vitest'

import { useArticleDelete } from '@/composables/articles/useArticleDelete'

function createState(overrides = {}) {
  const remove = vi.fn().mockResolvedValue({})
  const ensureSelectedMembershipActive = vi.fn().mockResolvedValue(undefined)
  const closeArticleDrawerImmediately = vi.fn()
  const loadArticles = vi.fn().mockResolvedValue(undefined)
  const getApiErrorMessage = vi.fn((error, fallback) => error?.message || fallback)

  const deps = {
    form: reactive({ id: null }),
    articlesApi: { remove },
    ensureSelectedMembershipActive,
    closeArticleDrawerImmediately,
    loadArticles,
    notice: ref({ type: 'info', message: '' }),
    getApiErrorMessage,
    ...overrides,
  }

  return {
    deps,
    state: useArticleDelete(deps),
    remove,
    ensureSelectedMembershipActive,
    closeArticleDrawerImmediately,
    loadArticles,
  }
}

describe('article delete flow', () => {
  it('revalidates membership before delete and refreshes the list', async () => {
    const { deps, state, remove, ensureSelectedMembershipActive, loadArticles } = createState()
    const article = { id: 12, title: 'Удалить' }

    state.requestDeleteArticle(article)
    expect(state.deleteConfirmVisible.value).toBe(true)

    await expect(state.deleteArticle()).resolves.toBe(true)

    expect(ensureSelectedMembershipActive).toHaveBeenCalledTimes(1)
    expect(remove).toHaveBeenCalledWith(12)
    expect(loadArticles).toHaveBeenCalledTimes(1)
    expect(deps.notice.value).toEqual({
      type: 'success',
      message: 'Статья удалена.',
    })
    expect(state.deleteConfirmVisible.value).toBe(false)
    expect(state.deleteTarget.value).toBeNull()
  })

  it('closes the editor when the currently edited article is deleted', async () => {
    const form = reactive({ id: 7 })
    const { state, closeArticleDrawerImmediately } = createState({ form })

    state.requestDeleteArticle({ id: 7, title: 'Текущая' })
    await state.deleteArticle()

    expect(closeArticleDrawerImmediately).toHaveBeenCalledTimes(1)
  })

  it('keeps the dialog open and exposes an API error when delete fails', async () => {
    const remove = vi.fn().mockRejectedValue(new Error('delete failed'))
    const { state, loadArticles } = createState({ articlesApi: { remove } })

    state.requestDeleteArticle({ id: 3, title: 'Ошибка' })
    await expect(state.deleteArticle()).resolves.toBe(false)

    expect(state.deleteConfirmVisible.value).toBe(true)
    expect(state.deleteTarget.value?.id).toBe(3)
    expect(state.deleteError.value).toBe('delete failed')
    expect(loadArticles).not.toHaveBeenCalled()
    expect(state.deletingId.value).toBeNull()
  })
})
