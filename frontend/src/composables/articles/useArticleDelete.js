import { ref } from 'vue'

export function useArticleDelete({
  form,
  articlesApi,
  ensureSelectedMembershipActive,
  closeArticleDrawerImmediately,
  loadArticles,
  notice,
  getApiErrorMessage,
}) {
  const deleteTarget = ref(null)
  const deleteConfirmVisible = ref(false)
  const deletingId = ref(null)
  const deleteError = ref('')

  function requestDeleteArticle(article) {
    deleteTarget.value = article
    deleteError.value = ''
    deleteConfirmVisible.value = true
  }

  function closeDeleteDialog() {
    if (deletingId.value !== null) {
      return false
    }

    deleteConfirmVisible.value = false
    deleteTarget.value = null
    deleteError.value = ''
    return true
  }

  async function deleteArticle() {
    const article = deleteTarget.value

    if (!article || deletingId.value !== null) {
      return false
    }

    deletingId.value = article.id
    deleteError.value = ''

    try {
      await ensureSelectedMembershipActive()
      await articlesApi.remove(article.id)

      if (Number(form.id) === Number(article.id)) {
        closeArticleDrawerImmediately()
      }

      notice.value = {
        type: 'success',
        message: 'Статья удалена.',
      }

      deleteConfirmVisible.value = false
      deleteTarget.value = null
      await loadArticles()
      return true
    } catch (error) {
      deleteError.value = getApiErrorMessage(
        error,
        'Не удалось удалить статью'
      )
      return false
    } finally {
      deletingId.value = null
    }
  }

  return {
    deleteTarget,
    deleteConfirmVisible,
    deletingId,
    deleteError,
    requestDeleteArticle,
    closeDeleteDialog,
    deleteArticle,
  }
}
