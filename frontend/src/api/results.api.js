import {
  sanitizeEmployeeResultData,
} from '@/utils/resultContracts'

import http from './http'

export const resultsApi = {
  getEmployeeSkills(config = {}) {
    return http.get(
      '/results/employee/skills',
      config
    )
  },

  getMentorSkills(config = {}) {
    return http.get(
      '/results/mentor/skills',
      config
    )
  },

  getMentorArticles(skillId, config = {}) {
    return http.get(
      '/results/mentor/articles',
      {
        ...config,
        params: {
          skillId,
        },
      }
    )
  },

  getMentorAssessments(articleId, config = {}) {
    return http.get(
      '/results/mentor/assessments',
      {
        ...config,
        params: {
          articleId,
        },
      }
    )
  },

  getMentorTeams(assessmentId, config = {}) {
    return http.get(
      '/results/mentor/teams',
      {
        ...config,
        params: {
          assessmentId,
        },
      }
    )
  },

  getMentorEmployees(teamId, config = {}) {
    return http.get(
      '/results/mentor/employees',
      {
        ...config,
        params: {
          teamId,
        },
      }
    )
  },

  getMentorData(params = {}, config = {}) {
    return http.get(
      '/results/mentor/data',
      {
        ...config,
        params,
      }
    )
  },

  getReviewQueue(params = {}, config = {}) {
    return http.get(
      '/results/mentor/review',
      {
        ...config,
        params,
      }
    )
  },

  gradeResponse(responseId, data) {
    return http.put(
      `/results/mentor/responses/${responseId}/grade`,
      data
    )
  },

  acceptResponse(responseId) {
    return http.post(
      `/results/mentor/responses/${responseId}/accept`
    )
  },

  regradeResponse(responseId) {
    return http.post(
      `/results/mentor/responses/${responseId}/ai-regrade`
    )
  },

  async getEmployeeData(params = {}, config = {}) {
    const response = await http.get(
      '/results/employee/data',
      {
        ...config,
        params,
      }
    )

    return {
      ...response,
      data: sanitizeEmployeeResultData(
        response?.data
      ),
    }
  },
}
