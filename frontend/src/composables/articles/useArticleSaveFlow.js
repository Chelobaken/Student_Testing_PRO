import { computed, ref } from 'vue'
import { listFromResponse } from '@/utils/apiData'
import {
  FORM_FIELD_ERROR_SUMMARY,
  setFormFieldError,
} from '@/utils/formErrorLifecycle'

/**
 * Saves a article core first, then its assessment links and pending materials.
 * The server id becomes part of the editor immediately after create succeeds:
 * a dependent failure must never turn the next Save into a second POST.
 */
export function useArticleSaveFlow({
  form,
  formError,
  formFieldErrors,
  focusFormErrors = null,
  articleFormMode,
  selectedSkill,
  selectedMembership,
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
  articlesApi,
  getApiErrorMessage,
}) {
  const partialCreateState = ref(null)

  function structuredFieldErrors(error) {
    const details =
      error?.response?.data?.details

    if (!details) {
      return {}
    }

    if (
      details &&
      typeof details === 'object' &&
      !Array.isArray(details)
    ) {
      const result = {}

      for (const [field, value] of Object.entries(details)) {
        const messages = Array.isArray(value)
          ? value
          : value == null
            ? []
            : [value]

        const normalized = messages
          .map((item) => String(item ?? '').trim())
          .filter(Boolean)

        if (normalized.length) {
          result[field] = normalized
        }
      }

      return result
    }

    return {}
  }

  const partialCreatePending = computed(() => Boolean(
    partialCreateState.value &&
    Number(partialCreateState.value.id) === Number(form.id)
  ))

  function resetPartialCreate() {
    partialCreateState.value = null
  }

  function articleValidation() {
    if (!selectedMembership.value || !selectedSkill.value) {
      return { field: null, message: 'Выберите навык наставника.' }
    }

    const title = String(form.title ?? '').trim()
    const description = String(form.description ?? '').trim()

    if (!title) {
      return { field: 'title', message: 'Введите название статьи.' }
    }

    if (title.length > 200) {
      return { field: 'title', message: 'Название статьи не может быть длиннее 200 символов.' }
    }

    if (description.length > 2000) {
      return { field: 'description', message: 'Описание статьи не может быть длиннее 2000 символов.' }
    }

    return null
  }

  function nextOrdinal() {
    return articles.value.reduce(
      (max, article) => Math.max(max, Number(article.ordinal ?? 0)),
      0
    ) + 1
  }

  function slugifyArticleTitle(value) {
    return String(value || '')
      .trim()
      .toLowerCase()
      .replace(/[^a-zа-яё0-9]+/gi, '-')
      .replace(/^-+|-+$/g, '')
      .slice(0, 80) || 'article'
  }

  function buildArticleContentKey(title, articleId = null) {
    const suffix = articleId || Date.now()
    return `article-${suffix}-${slugifyArticleTitle(title)}`
  }

  function articleCoreSignature(payload) {
    return JSON.stringify(payload)
  }

  function upsertArticle(article) {
    const articleId = Number(article?.id ?? 0)

    if (!articleId) {
      return
    }

    const next = articles.value.filter(
      (item) => Number(item.id) !== articleId
    )

    next.push(article)
    next.sort(
      (left, right) =>
        Number(left.ordinal ?? 0) - Number(right.ordinal ?? 0) ||
        String(left.title ?? '').localeCompare(
          String(right.title ?? ''),
          'ru'
        )
    )

    articles.value = next
  }

  async function syncArticleAssessments(articleId, selectedAssessmentIds) {
    const response = await articlesApi.setAssessments(
      articleId,
      {
        assessmentIds: [
          ...new Set(
            selectedAssessmentIds
              .map(Number)
              .filter(Boolean)
          ),
        ],
      }
    )

    const next = new Map(articleAssessmentsById.value)
    next.set(Number(articleId), listFromResponse(response))
    articleAssessmentsById.value = next
  }

  async function uploadPendingFiles(articleId, files) {
    const filesToUpload = Array.isArray(files)
      ? [...files]
      : []

    if (!filesToUpload.length) {
      return
    }

    await articlesApi.uploadMaterials(
      articleId,
      filesToUpload
    )

    pendingFiles.value = pendingFiles.value.filter(
      (file) => !filesToUpload.includes(file)
    )
    fileInputKey.value += 1
  }

  async function saveArticle() {
    if (saving?.value) {
      return false
    }

    formFieldErrors.value = {}
    formError.value = ''

    const validation =
      articleValidation()

    if (validation) {
      if (validation.field) {
        setFormFieldError(
          formFieldErrors,
          formError,
          validation.field,
          validation.message
        )
        await focusFormErrors?.()
      } else {
        formError.value = validation.message
      }

      return false
    }

    const editingId = form.id ? Number(form.id) : null
    const selectedAssessmentIds = Array.isArray(form.assessmentIds)
      ? [...form.assessmentIds]
      : []
    const filesToUpload = Array.isArray(pendingFiles.value)
      ? [...pendingFiles.value]
      : []

    const editingArticle = articles.value.find(
      (item) => Number(item.id) === editingId
    ) ?? null

    const payload = {
      skillId: Number(selectedSkill.value.id),
      skillMembershipId: Number(selectedMembership.value.id),
      // 0 / пусто — статья навыка без версии курса.
      courseVersionId: Number(form.courseVersionId) || null,
      ordinal: editingArticle?.ordinal || nextOrdinal(),
      title: String(form.title).trim(),
      description: String(form.description ?? '').trim() || null,
      contentFolderKey:
        editingArticle?.contentFolderKey ||
        buildArticleContentKey(
          form.title,
          editingArticle?.id || null
        ),
      linkedAssessmentId: null,
      publicVisible: Boolean(form.publicVisible),
      // Текст статьи в Markdown; пустая строка удаляет текст.
      body: String(form.body ?? ''),
    }

    const payloadSignature = articleCoreSignature(payload)
    const retryingPartialCreate = partialCreatePending.value

    beginSaving()

    try {
      // This check must stay on the mutation path; read-only membership
      // catalogs cannot stand in for the current authorization state.
      await ensureSelectedMembershipActive()

      let article

      if (
        retryingPartialCreate &&
        partialCreateState.value.coreSignature === payloadSignature
      ) {
        article = editingArticle ?? {
          ...payload,
          id: partialCreateState.value.id,
        }
      } else if (editingId) {
        const response = await articlesApi.update(editingId, payload)
        article = response.data
        upsertArticle(article)

        if (retryingPartialCreate) {
          partialCreateState.value = {
            ...partialCreateState.value,
            coreSignature: payloadSignature,
          }
        }
      } else {
        const response = await articlesApi.create(payload)
        article = response.data

        // Persist the new id BEFORE any dependent request. On failure,
        // retry will continue in edit mode, not create another article.
        form.id = article.id
        articleFormMode.value = 'edit'
        upsertArticle(article)
        partialCreateState.value = {
          id: Number(article.id),
          coreSignature: payloadSignature,
        }
      }

      await syncArticleAssessments(article.id, selectedAssessmentIds)
      await uploadPendingFiles(article.id, filesToUpload)

      const completedCreateFlow = partialCreatePending.value
      resetPartialCreate()

      notice.value = {
        type: 'success',
        message: completedCreateFlow
          ? 'Статья создана.'
          : 'Статья обновлена.',
      }

      finishSaving({ close: true })
      clearArticleDrawerState()
      await loadArticles()
    } catch (error) {
      const createdArticleNeedsFollowUp =
        partialCreatePending.value

      const fallback =
        createdArticleNeedsFollowUp
          ? 'Статья уже создана, но не удалось сохранить связанные ассессменты или материалы. Повторите сохранение — новая статья создана повторно не будет.'
          : editingId
            ? 'Не удалось обновить статью'
            : 'Не удалось создать статью'

      const fieldErrors =
        structuredFieldErrors(error)

      if (
        Object.keys(fieldErrors).length
      ) {
        formFieldErrors.value =
          fieldErrors

        formError.value =
          FORM_FIELD_ERROR_SUMMARY

        failSaving()
        await focusFormErrors?.()
        return
      }

      formFieldErrors.value = {}

      /*
       * Partial-create and authorization failures intentionally keep the
       * workflow-specific fallback as the primary message. Raw transport /
       * service messages such as "links unavailable" or "revoked" must not
       * hide the recovery instruction or mutation context.
       */
      formError.value =
        createdArticleNeedsFollowUp
          ? fallback
          : getApiErrorMessage(
              {
                ...error,
                message: '',
              },
              fallback
            )

      failSaving()
    }
  }

  return {
    partialCreatePending,
    resetPartialCreate,
    saveArticle,
  }
}
