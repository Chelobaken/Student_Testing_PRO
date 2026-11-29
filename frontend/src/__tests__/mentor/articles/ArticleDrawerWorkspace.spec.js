import { ref } from 'vue'
import { describe, expect, it, vi } from 'vitest'

import { useArticleDrawerWorkspace } from '@/composables/articles/useArticleDrawerWorkspace'

function createState(overrides = {}) {
  const deps = {
    canEdit: ref(true),
    saving: ref(false),
    articleDirty: ref(false),
    pendingFilesDirty: ref(false),
    partialCreatePending: ref(false),
    confirmCloseVisible: ref(false),
    openCreate: vi.fn(),
    openEdit: vi.fn(),
    closeImmediately: vi.fn(),
    discardAndClose: vi.fn(),
    clearArticleDrawerState: vi.fn(),
    loadMaterials: vi.fn().mockResolvedValue(undefined),
    notice: ref({ type: 'info', message: '' }),
    ...overrides,
  }

  return {
    deps,
    state: useArticleDrawerWorkspace(deps),
  }
}

describe('article drawer workspace', () => {
  it('opens create only when a mentor membership is selected', () => {
    const { deps, state } = createState({ canEdit: ref(false) })

    expect(state.openCreateArticle()).toBe(false)
    expect(deps.openCreate).not.toHaveBeenCalled()
    expect(deps.notice.value.message).toContain('Выберите навык')

    deps.canEdit.value = true
    expect(state.openCreateArticle()).toBe(true)
    expect(deps.clearArticleDrawerState).toHaveBeenCalledTimes(1)
    expect(deps.openCreate).toHaveBeenCalledTimes(1)
  })

  it('loads materials after opening an existing article', async () => {
    const { deps, state } = createState()
    const article = { id: 17, title: 'Статья' }

    await state.openEditArticle(article)

    expect(deps.clearArticleDrawerState).toHaveBeenCalledTimes(1)
    expect(deps.openEdit).toHaveBeenCalledWith(article)
    expect(deps.loadMaterials).toHaveBeenCalledWith(17)
  })

  it('protects dirty, pending-file and partial-create state from accidental close', () => {
    const articleDirty = ref(true)
    const { deps, state } = createState({ articleDirty })

    expect(state.requestArticleDrawerClose()).toBe(false)
    expect(deps.confirmCloseVisible.value).toBe(true)
    expect(deps.closeImmediately).not.toHaveBeenCalled()

    articleDirty.value = false
    deps.confirmCloseVisible.value = false
    deps.pendingFilesDirty.value = true
    expect(state.requestArticleDrawerClose()).toBe(false)
    expect(deps.confirmCloseVisible.value).toBe(true)

    deps.pendingFilesDirty.value = false
    deps.confirmCloseVisible.value = false
    deps.partialCreatePending.value = true
    expect(state.requestArticleDrawerClose()).toBe(false)
    expect(deps.confirmCloseVisible.value).toBe(true)
  })

  it('closes and clears a clean editor', () => {
    const { deps, state } = createState()

    expect(state.requestArticleDrawerClose()).toBe(true)
    expect(deps.closeImmediately).toHaveBeenCalledTimes(1)
    expect(deps.clearArticleDrawerState).toHaveBeenCalledTimes(1)
  })
})
