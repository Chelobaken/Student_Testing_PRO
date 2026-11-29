import {
  MENTOR_ROLES,
} from '../roles'

import {
  NAV_KEYS,
} from '@/navigation/navigation.config'

const mentorMeta = {
  requiresAuth: true,
  roles: MENTOR_ROLES,
  workspaceRoles: MENTOR_ROLES,
}

function navigationMeta(
  navKey,
  breadcrumbKey
) {
  return {
    ...mentorMeta,
    navKey,
    breadcrumbKey,
  }
}

export const mentorRoutes = [
  {
    path: '/mentor/questions',
    name: 'mentor-questions',

    component: () =>
      import(
        '@/views/mentor/QuestionsView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_QUESTIONS,
      'mentor-questions'
    ),
  },

  {
    path: '/mentor/assessments/create',
    name: 'mentor-assessment-create',

    component: () =>
      import(
        '@/views/mentor/AssessmentEditorView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_QUESTIONS,
      'mentor-assessment-create'
    ),
  },

  {
    path: '/mentor/articles',
    name: 'mentor-articles',

    component: () =>
      import(
        '@/views/mentor/ArticleManagementView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_ARTICLES,
      'mentor-articles'
    ),
  },

  {
    path: '/mentor/articles/:articleId/presentation',
    name: 'mentor-article-presentation',

    component: () =>
      import(
        '@/views/mentor/ArticlePresentationView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_ARTICLES,
      'mentor-article-presentation'
    ),
  },

  {
    path: '/mentor/topics',
    name: 'mentor-topics',

    component: () =>
      import(
        '@/views/mentor/TopicLibraryView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_TOPICS,
      'mentor-topics'
    ),
  },

  {
    path: '/mentor/courses',
    name: 'mentor-courses',

    component: () =>
      import(
        '@/views/mentor/CourseTemplatesView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_COURSES,
      'mentor-courses'
    ),
  },

  {
    path: '/mentor/review',
    name: 'mentor-review',

    component: () =>
      import(
        '@/views/results/ReviewQueueView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_REVIEW,
      'mentor-review'
    ),
  },

  {
    path: '/mentor/workload',
    name: 'mentor-workload',

    component: () =>
      import(
        '@/views/mentor/MentorWorkloadView.vue'
      ),

    meta: navigationMeta(
      NAV_KEYS.MENTOR_WORKLOAD,
      'mentor-workload'
    ),
  },
]
