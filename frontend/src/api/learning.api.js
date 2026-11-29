import {
  sanitizeEmployeeSubmitResult,
} from '@/utils/resultContracts'

import http from './http'
import { API_TIMEOUTS } from './timeouts'

export const learningApi = {
  getSkill(skillId, config = {}) {
    return http.get(
      `/public/learning/skills/${skillId}`,
      config
    )
  },

  getSkillArticles(skillId, config = {}) {
    return http.get(
      `/public/learning/skills/${skillId}/articles`,
      config
    )
  },

  getArticle(articleId, config = {}) {
    return http.get(
      `/public/learning/articles/${articleId}`,
      config
    )
  },

  getArticleMaterials(articleId, config = {}) {
    return http.get(
      `/public/learning/articles/${articleId}/materials`,
      config
    )
  },

  getArticleAssessments(articleId, config = {}) {
    return http.get(
      `/public/learning/articles/${articleId}/assessments`,
      config
    )
  },

  startAttempt(assignmentId) {
    return http.post(
      `/public/learning/assessment-assignments/${assignmentId}/attempts/start`
    )
  },

  async submitAttempt(
    attemptId,
    data
  ) {
    const response = await http.post(
      `/public/learning/attempts/${attemptId}/submit`,
      data,
      {
        timeout: API_TIMEOUTS.submitAttempt,
      }
    )

    return {
      ...response,
      data: sanitizeEmployeeSubmitResult(
        response?.data
      ),
    }
  },

  /** Текст статьи файлом: format — pdf | docx. */
  exportArticleText(articleId, format) {
    return http.get(
      `/public/learning/articles/${articleId}/text/export`,
      {
        params: { format },
        responseType: 'blob',
        timeout: API_TIMEOUTS.fileTransfer,
      }
    )
  },

  downloadMaterial(
    articleId,
    materialId
  ) {
    return http.get(
      `/public/learning/articles/${articleId}/materials/${materialId}/download`,
      {
        responseType: 'blob',
        timeout: API_TIMEOUTS.fileTransfer,
      }
    )
  },
}
