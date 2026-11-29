import http from './http'

export const membershipsApi = {
  getTeamMemberships(params = {}, config = {}) {
    return http.get(
      '/memberships/teams',
      { ...config, params }
    )
  },

  addPersonToTeam(teamId, data) {
    return http.post(`/memberships/teams/${teamId}`, data)
  },

  updateTeamMembershipStatus(membershipId, data) {
    return http.put(
      `/memberships/teams/memberships/${membershipId}/status`,
      data
    )
  },

  getSkillMemberships(params = {}, config = {}) {
    return http.get(
      '/memberships/skills',
      { ...config, params }
    )
  },

  getSkillMembership(membershipId, config = {}) {
    return http.get(
      `/memberships/skills/memberships/${membershipId}`,
      config
    )
  },

  addPersonToSkill(skillId, data) {
    return http.post(`/memberships/skills/${skillId}`, data)
  },

  updateSkillMembershipStatus(membershipId, data) {
    return http.put(
      `/memberships/skills/memberships/${membershipId}/status`,
      data
    )
  },

  updateSkillMembership(membershipId, data) {
    return http.put(
      `/memberships/skills/memberships/${membershipId}`,
      data
    )
  },
}
