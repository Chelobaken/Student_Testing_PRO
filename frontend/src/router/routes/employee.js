import {
  WORKSPACE_ROLES,
  LEARNING_ROLES,
  EMPLOYEE_LEARNING_ROLES,
  ASSESSMENT_TAKER_ROLES,
} from '../roles'

import {
  NAV_KEYS,
} from '@/navigation/navigation.config'

const authenticatedMeta = {
  requiresAuth: true,
  roles: WORKSPACE_ROLES,
}

const learningMeta = {
  requiresAuth: true,
  roles: LEARNING_ROLES,
}

const employeeLearningMeta = {
  requiresAuth: true,
  roles: EMPLOYEE_LEARNING_ROLES,
  workspaceRoles: EMPLOYEE_LEARNING_ROLES,
}

const assessmentTakingMeta = {
  requiresAuth: true,
  roles: ASSESSMENT_TAKER_ROLES,
  workspaceRoles: ASSESSMENT_TAKER_ROLES,
}

function navigationMeta(
  baseMeta,
  navKey,
  breadcrumbKey
) {
  return {
    ...baseMeta,
    navKey,
    breadcrumbKey,
  }
}

export const employeeRoutes = [
  {
    path: '/',
    name: 'home',

    component: () =>
      import(
        '@/views/HomeView.vue'
      ),

    meta: navigationMeta(
      authenticatedMeta,
      NAV_KEYS.HOME,
      'home'
    ),
  },

  {
    path: '/profile',
    name: 'profile',

    component: () =>
      import(
        '@/views/ProfileView.vue'
      ),

    meta: navigationMeta(
      authenticatedMeta,
      NAV_KEYS.PROFILE,
      'profile'
    ),
  },

  {
    path: '/skills',
    name: 'skills',

    component: () =>
      import(
        '@/views/skills/SkillsView.vue'
      ),

    meta: navigationMeta(
      learningMeta,
      NAV_KEYS.SKILLS,
      'skills'
    ),
  },

  {
    path: '/skills/:skillId',
    name: 'skill-details',

    component: () =>
      import(
        '@/views/skills/SkillDetailsView.vue'
      ),

    meta: navigationMeta(
      learningMeta,
      NAV_KEYS.SKILLS,
      'skill-details'
    ),
  },

  {
    path: '/skills/:skillId/articles',
    name: 'skill-articles',

    component: () =>
      import(
        '@/views/articles/SkillArticlesView.vue'
      ),

    meta: navigationMeta(
      employeeLearningMeta,
      NAV_KEYS.SKILLS,
      'skill-articles'
    ),
  },

  {
    path: '/articles/:articleId',
    name: 'article-details',

    component: () =>
      import(
        '@/views/articles/ArticleDetailsView.vue'
      ),

    meta: navigationMeta(
      employeeLearningMeta,
      NAV_KEYS.SKILLS,
      'article-details'
    ),
  },

  {
    path: '/assessments/:assessmentId',
    name: 'assessment',

    component: () =>
      import(
        '@/views/assessments/AssessmentView.vue'
      ),

    meta: navigationMeta(
      assessmentTakingMeta,
      NAV_KEYS.SKILLS,
      'assessment'
    ),
  },

  {
    path: '/results',
    name: 'results',

    component: () =>
      import(
        '@/views/results/ResultsView.vue'
      ),

    meta: navigationMeta(
      learningMeta,
      NAV_KEYS.RESULTS,
      'results'
    ),
  },
]
