import {
  ADMIN_ROLES,
} from '../roles'

import {
  NAV_KEYS,
} from '@/navigation/navigation.config'

const adminMeta = {
  requiresAuth: true,
  roles: ADMIN_ROLES,
  workspaceRoles: ADMIN_ROLES,
}

function navigationMeta(
  navKey,
  breadcrumbKey
) {
  return {
    ...adminMeta,
    navKey,
    breadcrumbKey,
  }
}

export const adminRoutes = [
  {
    path: '/admin/users',
    name: 'admin-users',

    component: () =>
      import(
        '@/views/admin/UsersView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_USERS,
      'admin-users'
    ),
  },

  {
    path: '/admin/roles',
    name: 'admin-roles',

    component: () =>
      import(
        '@/views/admin/RolesPermissionsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_ROLES,
      'admin-roles'
    ),
  },

  {
    path: '/admin/departments',
    name: 'admin-departments',

    component: () =>
      import(
        '@/views/admin/DepartmentsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_DEPARTMENTS,
      'admin-departments'
    ),
  },

  {
    path: '/admin/teams',
    name: 'admin-teams',

    component: () =>
      import(
        '@/views/admin/TeamsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_TEAMS,
      'admin-teams'
    ),
  },

  {
    path: '/admin/skills',
    name: 'admin-skills',

    component: () =>
      import(
        '@/views/admin/SkillsAdminView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_SKILLS,
      'admin-skills'
    ),
  },

  {
    path: '/admin/department-skills',
    name: 'admin-department-skills',

    component: () =>
      import(
        '@/views/admin/DepartmentSkillsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_DEPARTMENT_SKILLS,
      'admin-department-skills'
    ),
  },

  {
    path: '/admin/mentor-skills',
    name: 'admin-mentor-skills',

    component: () =>
      import(
        '@/views/admin/MentorSkillsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_MENTOR_SKILLS,
      'admin-mentor-skills'
    ),
  },

  {
    path: '/admin/mentoring',
    name: 'admin-mentoring',

    component: () =>
      import(
        '@/views/admin/MentoringAssignmentsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_MENTORING,
      'admin-mentoring'
    ),
  },

  {
    path: '/admin/database-backups',
    name: 'admin-database-backups',

    component: () =>
      import(
        '@/views/admin/DatabaseBackupsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_DATABASE_BACKUPS,
      'admin-database-backups'
    ),
  },

  {
    path: '/admin/ai-usage',
    name: 'admin-ai-usage',

    component: () =>
      import(
        '@/views/admin/AiUsageView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_AI_USAGE,
      'admin-ai-usage'
    ),
  },

  {
    path: '/admin/ai-settings',
    name: 'admin-ai-settings',

    component: () =>
      import(
        '@/views/admin/AiSettingsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.ADMIN_AI_SETTINGS,
      'admin-ai-settings'
    ),
  },
]
