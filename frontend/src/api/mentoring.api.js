import http from './http'

export const mentoringApi = {
  getAssignments(params = {}, config = {}) {
    return http.get('/mentoring/assignments', { ...config, params })
  },

  getAssignment(assignmentId, config = {}) {
    return http.get(
      `/mentoring/assignments/${assignmentId}`,
      config
    )
  },

  createAssignment(data) {
    return http.post('/mentoring/assignments', data)
  },

  updateAssignment(assignmentId, data) {
    return http.put(`/mentoring/assignments/${assignmentId}`, data)
  },

  getEnrollments(params = {}, config = {}) {
    return http.get(
      '/mentoring/enrollments',
      { ...config, params }
    )
  },

  getLoadTypes(config = {}) {
    return http.get('/mentoring/load-types', config)
  },

  createLoadType(data) {
    return http.post('/mentoring/load-types', data)
  },

  updateLoadType(loadTypeId, data) {
    return http.put(`/mentoring/load-types/${loadTypeId}`, data)
  },

  addLoadTypeToSkillMembership(skillMembershipId, data) {
    return http.post(
      `/mentoring/skill-memberships/${skillMembershipId}/load-types`,
      data
    )
  },

  getSkillLoadTypes(params = {}, config = {}) {
    return http.get(
      '/mentoring/skill-load-types',
      { ...config, params }
    )
  },


  getArticleAssignments(params = {}, config = {}) {
    return http.get(
      '/mentoring/article-assignments',
      { ...config, params }
    )
  },

  createArticleAssignment(mentoringAssignmentId, data) {
    return http.post(
      `/mentoring/assignments/${mentoringAssignmentId}/article-assignments`,
      data
    )
  },

  updateArticleAssignmentStatus(articleAssignmentId, data) {
    return http.put(
      `/mentoring/article-assignments/${articleAssignmentId}/status`,
      data
    )
  },
}
