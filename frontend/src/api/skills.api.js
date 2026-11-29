import http from './http'

export const skillsApi = {
  getAll(config = {}) {
    return http.get('/skills', config)
  },

  getById(skillId, config = {}) {
    return http.get(`/skills/${skillId}`, config)
  },

  create(data) {
    return http.post('/skills', data)
  },

  update(skillId, data) {
    return http.put(`/skills/${skillId}`, data)
  },

  remove(skillId) {
    return http.delete(`/skills/${skillId}`)
  },
}
