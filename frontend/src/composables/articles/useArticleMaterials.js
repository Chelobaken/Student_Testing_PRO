import {
  computed,
  ref,
  unref,
} from 'vue'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

/**
 * Owns article material state and material-only API operations.
 * Pending files stay shared with useArticleSaveFlow so a partial create retry
 * can continue uploading the same files without creating the article again.
 */
export function useArticleMaterials({
  articleId,
  articlesApi,
  ensureSelectedMembershipActive,
  formError,
  getApiErrorMessage,
}) {
  const materials = ref([])
  const pendingFiles = ref([])
  const fileInputKey = ref(0)
  const loadingMaterials = ref(false)

  const deleteTarget = ref(null)
  const deleteConfirmVisible = ref(false)
  const deletingMaterialId = ref(null)
  const deleteError = ref('')

  const materialsRequest = createLatestRequestGuard()

  const pendingFilesDirty = computed(() => pendingFiles.value.length > 0)

  function currentArticleId() {
    return Number(unref(articleId) ?? 0)
  }

  // Сканы, распознанные в редакторе текста, ждут сохранения статьи вместе с остальными файлами.
  // Выбор файлов в блоке материалов заменяет только «свои» файлы и не сбрасывает сканы.
  const scanFiles = new WeakSet()

  function setPendingFiles(files) {
    const selected = Array.isArray(files)
      ? files
      : Array.from(files ?? [])
    pendingFiles.value = [
      ...pendingFiles.value.filter((file) => scanFiles.has(file)),
      ...selected,
    ]
  }

  function addScanFiles(files) {
    const added = Array.from(files ?? []).filter((file) => !pendingFiles.value.includes(file))
    added.forEach((file) => scanFiles.add(file))
    pendingFiles.value = [...pendingFiles.value, ...added]
  }

  function removePendingFile(index) {
    pendingFiles.value = pendingFiles.value.filter(
      (_, itemIndex) => itemIndex !== index
    )
  }

  function requestDeleteMaterial(material) {
    deleteTarget.value = material
    deleteError.value = ''
    deleteConfirmVisible.value = true
  }

  function closeDeleteDialog({ force = false } = {}) {
    if (!force && deletingMaterialId.value !== null) {
      return
    }

    deleteConfirmVisible.value = false
    deleteTarget.value = null
    deleteError.value = ''
  }

  function resetMaterials() {
    materialsRequest.invalidate()
    materials.value = []
    pendingFiles.value = []
    loadingMaterials.value = false
    fileInputKey.value += 1
    closeDeleteDialog()
  }

  async function loadMaterials(articleIdOverride = currentArticleId()) {
    const requestId = materialsRequest.begin()
    const id = Number(articleIdOverride ?? 0)

    materials.value = []

    if (!id) {
      loadingMaterials.value = false
      return
    }

    loadingMaterials.value = true

    try {
      const response = await articlesApi.getMaterials(id)

      if (!materialsRequest.isCurrent(requestId)) {
        return
      }

      materials.value = listFromResponse(response)
    } catch (error) {
      if (!materialsRequest.isCurrent(requestId)) {
        return
      }

      formError.value = getApiErrorMessage(
        error,
        'Не удалось загрузить материалы статьи'
      )
    } finally {
      if (materialsRequest.isCurrent(requestId)) {
        loadingMaterials.value = false
      }
    }
  }

  async function deleteMaterial() {
    const id = currentArticleId()
    const material = deleteTarget.value

    if (!id || !material || deletingMaterialId.value !== null) {
      return
    }

    deletingMaterialId.value = material.id
    deleteError.value = ''

    try {
      await ensureSelectedMembershipActive()
      await articlesApi.removeMaterial(id, material.id)

      materials.value = materials.value.filter(
        (item) => Number(item.id) !== Number(material.id)
      )

      deleteConfirmVisible.value = false
      deleteTarget.value = null
    } catch (error) {
      deleteError.value = getApiErrorMessage(
        error,
        'Не удалось удалить материал'
      )
    } finally {
      deletingMaterialId.value = null
    }
  }

  async function downloadMaterial(material) {
    const id = currentArticleId()

    if (!id || !material) {
      return
    }

    try {
      const response = await articlesApi.downloadMaterial(
        id,
        material.id
      )

      const url = URL.createObjectURL(response.data)
      const anchor = document.createElement('a')

      anchor.href = url
      anchor.download = material.fileName || `material-${material.id}`
      anchor.click()
      URL.revokeObjectURL(url)
    } catch (error) {
      formError.value = getApiErrorMessage(
        error,
        'Не удалось скачать материал'
      )
    }
  }

  return {
    materials,
    pendingFiles,
    fileInputKey,
    loadingMaterials,
    pendingFilesDirty,
    materialDeleteTarget: deleteTarget,
    materialDeleteConfirmVisible: deleteConfirmVisible,
    deletingMaterialId,
    materialDeleteError: deleteError,
    setPendingFiles,
    addScanFiles,
    removePendingFile,
    requestDeleteMaterial,
    closeMaterialDeleteDialog: closeDeleteDialog,
    resetMaterials,
    loadMaterials,
    deleteMaterial,
    downloadMaterial,
  }
}
