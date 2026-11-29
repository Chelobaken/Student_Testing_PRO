export function useArticleDrawerWorkspace({
  canEdit,
  saving,
  articleDirty,
  pendingFilesDirty,
  partialCreatePending,
  confirmCloseVisible,
  openCreate,
  openEdit,
  closeImmediately,
  discardAndClose,
  clearArticleDrawerState,
  loadMaterials,
  notice,
}) {
  function openCreateArticle() {
    if (!canEdit.value) {
      notice.value = {
        type: 'danger',
        message: 'Выберите навык наставника.',
      }
      return false
    }

    clearArticleDrawerState()
    openCreate()
    return true
  }

  async function openEditArticle(article) {
    clearArticleDrawerState()
    openEdit(article)
    await loadMaterials(article.id)
  }

  function requestArticleDrawerClose() {
    if (saving.value) {
      return false
    }

    if (
      articleDirty.value ||
      pendingFilesDirty.value ||
      partialCreatePending.value
    ) {
      confirmCloseVisible.value = true
      return false
    }

    closeImmediately()
    clearArticleDrawerState()
    return true
  }

  function handleArticleDrawerVisibility(nextValue) {
    if (nextValue) {
      return true
    }

    return requestArticleDrawerClose()
  }

  function discardArticleDrawer() {
    discardAndClose()
    clearArticleDrawerState()
  }

  function closeArticleDrawerImmediately() {
    closeImmediately()
    clearArticleDrawerState()
  }

  return {
    openCreateArticle,
    openEditArticle,
    requestArticleDrawerClose,
    handleArticleDrawerVisibility,
    discardArticleDrawer,
    closeArticleDrawerImmediately,
  }
}
