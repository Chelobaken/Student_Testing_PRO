import http from './http'
import { API_TIMEOUTS } from './timeouts'

export const articlesApi = {
  getAll(params = {}, config = {}) {
    return http.get('/articles', { ...config, params })
  },

  getOne(articleId, config = {}) {
    return http.get(`/articles/${articleId}`, config)
  },

  create(data) {
    return http.post('/articles', data)
  },

  update(articleId, data) {
    return http.put(`/articles/${articleId}`, data)
  },

  remove(articleId) {
    return http.delete(`/articles/${articleId}`)
  },

  getAssessments(articleId, config = {}) {
    return http.get(`/articles/${articleId}/assessments`, config)
  },

  setAssessments(articleId, data) {
    return http.put(`/articles/${articleId}/assessments`, data)
  },

  getMaterials(articleId, config = {}) {
    return http.get(
      `/articles/${articleId}/materials`,
      config
    )
  },


  uploadMaterials(articleId, files) {
    const formData = new FormData()

    Array.from(files ?? []).forEach((file) => {
      formData.append('files', file)
    })

    return http.post(
      `/articles/${articleId}/materials`,
      formData,
      {
        timeout: API_TIMEOUTS.fileTransfer,
      }
    )
  },

  downloadMaterial(articleId, materialId) {
    return http.get(
      `/articles/${articleId}/materials/${materialId}/download`,
      {
        responseType: 'blob',
        timeout: API_TIMEOUTS.fileTransfer,
      }
    )
  },

  /** Текст статьи файлом: format — docx | pdf. */
  exportText(articleId, format) {
    return http.get(
      `/articles/${articleId}/text/export`,
      {
        params: { format },
        responseType: 'blob',
        timeout: API_TIMEOUTS.fileTransfer,
      }
    )
  },

  saveTextAsMaterial(articleId, format) {
    return http.post(
      `/articles/${articleId}/text/materials`,
      null,
      { params: { format } }
    )
  },

  removeMaterial(articleId, materialId) {
    return http.delete(
      `/articles/${articleId}/materials/${materialId}`
    )
  },
}
