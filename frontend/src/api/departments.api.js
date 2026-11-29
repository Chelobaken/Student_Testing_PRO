import http from './http'

export const departmentsApi = {
  getAll(config = {}) {
    return http.get('/departments', config)
  },

  getById(departmentId, config = {}) {
    return http.get(`/departments/${departmentId}`, config)
  },

  create(data) {
    return http.post('/departments', data)
  },

  update(departmentId, data) {
    return http.put(`/departments/${departmentId}`, data)
  },

  remove(departmentId) {
    return http.delete(`/departments/${departmentId}`)
  },

  getSkills(departmentId, config = {}) {
    return http.get(
      `/departments/${departmentId}/skills`,
      config
    )
  },

  addSkill(departmentId, skillId) {
    return http.post(
      `/departments/${departmentId}/skills/${skillId}`
    )
  },

  removeSkill(departmentId, skillId) {
    return http.delete(
      `/departments/${departmentId}/skills/${skillId}`
    )
  },
}
