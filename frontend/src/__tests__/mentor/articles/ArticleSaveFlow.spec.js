import {
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from 'vitest'
import { reactive, ref } from 'vue'
import { useArticleSaveFlow } from '@/composables/articles/useArticleSaveFlow'

function createHarness({ existingArticle = null, files = [] } = {}) {
  const form = reactive({
    id: existingArticle?.id ?? null,
    title: existingArticle?.title ?? 'Первая статья',
    description: existingArticle?.description ?? '',
    publicVisible: true,
    assessmentIds: [3, 3, '4', 0],
  })
  const formError = ref('')
  const formFieldErrors = ref({})
  const articleFormMode = ref(existingArticle ? 'edit' : 'create')
  const articles = ref(existingArticle ? [existingArticle] : [])
  const articleAssessmentsById = ref(new Map())
  const pendingFiles = ref(files)
  const fileInputKey = ref(0)
  const notice = ref({ type: 'info', message: '' })

  const api = {
    create: vi.fn(async (payload) => ({ data: { id: 100, ...payload } })),
    update: vi.fn(async (id, payload) => ({ data: { id, ...payload } })),
    setAssessments: vi.fn(async () => ({ data: [{ id: 3 }, { id: 4 }] })),
    uploadMaterials: vi.fn(async () => ({ data: [] })),
  }
  const ensureSelectedMembershipActive = vi.fn(async () => undefined)
  const beginSaving = vi.fn()
  const saving = ref(false)
  const finishSaving = vi.fn()
  const failSaving = vi.fn()
  const loadArticles = vi.fn(async () => undefined)
  const clearArticleDrawerState = vi.fn()

  const flow = useArticleSaveFlow({
    form,
    formError,
    formFieldErrors,
    articleFormMode,
    selectedSkill: ref({ id: 20 }),
    selectedMembership: ref({ id: 10 }),
    ensureSelectedMembershipActive,
    articles,
    articleAssessmentsById,
    pendingFiles,
    fileInputKey,
    notice,
    beginSaving,
    saving,
    finishSaving,
    failSaving,
    loadArticles,
    clearArticleDrawerState,
    articlesApi: api,
    getApiErrorMessage: (_error, fallback) => fallback,
  })

  return {
    ...flow,
    form,
    formError,
    formFieldErrors,
    articleFormMode,
    articles,
    articleAssessmentsById,
    pendingFiles,
    fileInputKey,
    notice,
    api,
    ensureSelectedMembershipActive,
    beginSaving,
    saving,
    finishSaving,
    failSaving,
    loadArticles,
    clearArticleDrawerState,
  }
}

describe('article save flow', () => {
  beforeEach(() => vi.clearAllMocks())


  it('ignores a repeated save while the previous mutation is still pending', async () => {
    const h = createHarness()
    h.saving.value = true

    const result = await h.saveArticle()

    expect(result).toBe(false)
    expect(h.beginSaving).not.toHaveBeenCalled()
    expect(h.ensureSelectedMembershipActive).not.toHaveBeenCalled()
    expect(h.api.create).not.toHaveBeenCalled()
    expect(h.api.update).not.toHaveBeenCalled()
  })

  it('creates the article once, records its id, and saves dependent data', async () => {
    const file = { name: 'notes.pdf' }
    const h = createHarness({ files: [file] })

    await h.saveArticle()

    expect(h.ensureSelectedMembershipActive).toHaveBeenCalledTimes(1)
    expect(h.api.create).toHaveBeenCalledTimes(1)
    expect(h.api.update).not.toHaveBeenCalled()
    expect(h.form.id).toBe(100)
    expect(h.articleFormMode.value).toBe('edit')
    expect(h.api.setAssessments).toHaveBeenCalledWith(100, { assessmentIds: [3, 4] })
    expect(h.api.uploadMaterials).toHaveBeenCalledWith(100, [file])
    expect(h.pendingFiles.value).toEqual([])
    expect(h.fileInputKey.value).toBe(1)
    expect(h.partialCreatePending.value).toBe(false)
    expect(h.notice.value.message).toBe('Статья создана.')
    expect(h.finishSaving).toHaveBeenCalledWith({ close: true })
    expect(h.loadArticles).toHaveBeenCalledTimes(1)
  })

  it('does not issue a second POST or an unnecessary PUT after assessment-link failure', async () => {
    const h = createHarness()
    h.api.setAssessments
      .mockRejectedValueOnce(new Error('links unavailable'))
      .mockResolvedValue({ data: [] })

    await h.saveArticle()

    expect(h.form.id).toBe(100)
    expect(h.articleFormMode.value).toBe('edit')
    expect(h.partialCreatePending.value).toBe(true)
    expect(h.formError.value).toContain('Статья уже создана')
    expect(h.failSaving).toHaveBeenCalledTimes(1)
    expect(h.api.uploadMaterials).not.toHaveBeenCalled()

    await h.saveArticle()

    expect(h.api.create).toHaveBeenCalledTimes(1)
    expect(h.api.update).not.toHaveBeenCalled()
    expect(h.api.setAssessments).toHaveBeenCalledTimes(2)
    expect(h.partialCreatePending.value).toBe(false)
    expect(h.notice.value.message).toBe('Статья создана.')
  })

  it('keeps pending files after upload failure and retries on the same article', async () => {
    const file = { name: 'notes.pdf' }
    const h = createHarness({ files: [file] })
    h.api.uploadMaterials
      .mockRejectedValueOnce(new Error('upload unavailable'))
      .mockResolvedValue({ data: [] })

    await h.saveArticle()

    expect(h.form.id).toBe(100)
    expect(h.partialCreatePending.value).toBe(true)
    expect(h.pendingFiles.value).toEqual([file])
    expect(h.fileInputKey.value).toBe(0)
    expect(h.articleAssessmentsById.value.get(100)).toEqual([{ id: 3 }, { id: 4 }])

    await h.saveArticle()

    expect(h.api.create).toHaveBeenCalledTimes(1)
    expect(h.api.update).not.toHaveBeenCalled()
    expect(h.api.uploadMaterials).toHaveBeenCalledTimes(2)
    expect(h.api.uploadMaterials).toHaveBeenLastCalledWith(100, [file])
    expect(h.pendingFiles.value).toEqual([])
    expect(h.fileInputKey.value).toBe(1)
    expect(h.partialCreatePending.value).toBe(false)
  })

  it('updates the existing id when core fields change during partial-create retry', async () => {
    const h = createHarness()
    h.api.setAssessments
      .mockRejectedValueOnce(new Error('links unavailable'))
      .mockResolvedValue({ data: [] })

    await h.saveArticle()
    h.form.title = 'Исправленное название'
    await h.saveArticle()

    expect(h.api.create).toHaveBeenCalledTimes(1)
    expect(h.api.update).toHaveBeenCalledTimes(1)
    expect(h.api.update).toHaveBeenCalledWith(
      100,
      expect.objectContaining({ title: 'Исправленное название' })
    )
    expect(h.notice.value.message).toBe('Статья создана.')
  })

  it('updates an existing article without switching into partial-create mode', async () => {
    const h = createHarness({ existingArticle: {
      id: 27,
      ordinal: 5,
      title: 'Было',
      contentFolderKey: 'existing-folder',
    } })
    h.form.title = 'Стало'

    await h.saveArticle()

    expect(h.api.create).not.toHaveBeenCalled()
    expect(h.api.update).toHaveBeenCalledWith(
      27,
      expect.objectContaining({
        ordinal: 5,
        title: 'Стало',
        contentFolderKey: 'existing-folder',
      })
    )
    expect(h.notice.value.message).toBe('Статья обновлена.')
    expect(h.partialCreatePending.value).toBe(false)
  })

  it('revalidates the mentor membership before performing any mutation', async () => {
    const h = createHarness()
    h.ensureSelectedMembershipActive.mockRejectedValue(new Error('revoked'))

    await h.saveArticle()

    expect(h.api.create).not.toHaveBeenCalled()
    expect(h.api.update).not.toHaveBeenCalled()
    expect(h.api.setAssessments).not.toHaveBeenCalled()
    expect(h.form.id).toBeNull()
    expect(h.formError.value).toBe('Не удалось создать статью')
    expect(h.failSaving).toHaveBeenCalledTimes(1)
  })

  it('keeps linked assessments and files bound to the save snapshot across async revalidation', async () => {
    const firstFile = { name: 'first.pdf' }
    const secondFile = { name: 'second.pdf' }
    const h = createHarness({ files: [firstFile] })

    let releaseMembership
    h.ensureSelectedMembershipActive.mockImplementation(() => new Promise((resolve) => {
      releaseMembership = () => resolve(undefined)
    }))

    const saving = h.saveArticle()

    await vi.waitFor(() => {
      expect(h.ensureSelectedMembershipActive).toHaveBeenCalledTimes(1)
    })

    h.form.assessmentIds = [99]
    h.pendingFiles.value = [firstFile, secondFile]

    releaseMembership()
    await saving

    expect(h.api.setAssessments).toHaveBeenCalledWith(100, { assessmentIds: [3, 4] })
    expect(h.api.uploadMaterials).toHaveBeenCalledWith(100, [firstFile])
    expect(h.pendingFiles.value).toEqual([secondFile])
  })

})
