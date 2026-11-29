import http from './http'

export const teamsApi = {
  getAll(params = {}, config = {}) {
    return http.get(
      '/teams',
      { ...config, params }
    )
  },

  getById(teamId, config = {}) {
    return http.get(`/teams/${teamId}`, config)
  },

  create(data) {
    return http.post('/teams', data)
  },

  update(teamId, data) {
    return http.put(`/teams/${teamId}`, data)
  },

  remove(teamId) {
    return http.delete(`/teams/${teamId}`)
  },
}
