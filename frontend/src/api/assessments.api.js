import http from './http'

export const assessmentsApi = {
  getAll(params = {}, config = {}) {
    return http.get('/assessments', { ...config, params })
  },

  create(data) {
    return http.post('/assessments', data)
  },

  delete(assessmentId) {
    return http.delete(`/assessments/${assessmentId}`)
  },

  createAssignments(assessmentId, data) {
    return http.post(`/assessments/${assessmentId}/assignments`, data)
  },
}
