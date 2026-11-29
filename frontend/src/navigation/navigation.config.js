export const NAV_KEYS = Object.freeze({
  HOME: 'home',
  PROFILE: 'profile',
  SKILLS: 'skills',
  RESULTS: 'results',

  MENTOR_QUESTIONS: 'mentor-questions',
  MENTOR_ASSESSMENT_CREATE: 'mentor-assessment-create',
  MENTOR_ARTICLES: 'mentor-articles',
  MENTOR_TOPICS: 'mentor-topics',
  MENTOR_COURSES: 'mentor-courses',
  MENTOR_WORKLOAD: 'mentor-workload',
  MENTOR_REVIEW: 'mentor-review',

  ADMIN_USERS: 'admin-users',
  ADMIN_ROLES: 'admin-roles',
  ADMIN_DEPARTMENTS: 'admin-departments',
  ADMIN_TEAMS: 'admin-teams',
  ADMIN_SKILLS: 'admin-skills',
  ADMIN_DEPARTMENT_SKILLS: 'admin-department-skills',
  ADMIN_MENTOR_SKILLS: 'admin-mentor-skills',
  ADMIN_MENTORING: 'admin-mentoring',
  ADMIN_DATABASE_BACKUPS: 'admin-database-backups',
  ADMIN_AI_USAGE: 'admin-ai-usage',
  ADMIN_AI_SETTINGS: 'admin-ai-settings',
})

export const NAVIGATION_DESTINATIONS = Object.freeze({
  [NAV_KEYS.HOME]: {
    key: NAV_KEYS.HOME,
    label: 'Главная',
    icon: 'pi pi-home',
    routeName: 'home',
  },

  [NAV_KEYS.PROFILE]: {
    key: NAV_KEYS.PROFILE,
    label: 'Профиль',
    icon: 'pi pi-user',
    routeName: 'profile',
  },

  [NAV_KEYS.SKILLS]: {
    key: NAV_KEYS.SKILLS,
    label: 'Навыки',
    icon: 'pi pi-book',
    routeName: 'skills',
  },

  [NAV_KEYS.RESULTS]: {
    key: NAV_KEYS.RESULTS,
    label: 'Результаты',
    icon: 'pi pi-chart-bar',
    routeName: 'results',
  },

  [NAV_KEYS.MENTOR_QUESTIONS]: {
    key: NAV_KEYS.MENTOR_QUESTIONS,
    label: 'Вопросы',
    icon: 'pi pi-question-circle',
    routeName: 'mentor-questions',
  },

  [NAV_KEYS.MENTOR_ASSESSMENT_CREATE]: {
    key: NAV_KEYS.MENTOR_ASSESSMENT_CREATE,
    label: 'Создать ассессмент',
    icon: 'pi pi-plus-circle',
    routeName: 'mentor-assessment-create',
  },

  [NAV_KEYS.MENTOR_ARTICLES]: {
    key: NAV_KEYS.MENTOR_ARTICLES,
    label: 'Статьи',
    icon: 'pi pi-file',
    routeName: 'mentor-articles',
  },

  [NAV_KEYS.MENTOR_TOPICS]: {
    key: NAV_KEYS.MENTOR_TOPICS,
    label: 'Темы навыка',
    icon: 'pi pi-tags',
    routeName: 'mentor-topics',
  },

  [NAV_KEYS.MENTOR_COURSES]: {
    key: NAV_KEYS.MENTOR_COURSES,
    label: 'Шаблоны курса',
    icon: 'pi pi-clone',
    routeName: 'mentor-courses',
  },

  [NAV_KEYS.MENTOR_WORKLOAD]: {
    key: NAV_KEYS.MENTOR_WORKLOAD,
    label: 'Моя нагрузка',
    icon: 'pi pi-calendar',
    routeName: 'mentor-workload',
  },

  [NAV_KEYS.MENTOR_REVIEW]: {
    key: NAV_KEYS.MENTOR_REVIEW,
    label: 'Проверка ответов',
    icon: 'pi pi-check-square',
    routeName: 'mentor-review',
  },

  [NAV_KEYS.ADMIN_USERS]: {
    key: NAV_KEYS.ADMIN_USERS,
    label: 'Пользователи',
    icon: 'pi pi-users',
    routeName: 'admin-users',
  },

  [NAV_KEYS.ADMIN_ROLES]: {
    key: NAV_KEYS.ADMIN_ROLES,
    label: 'Роли и права',
    icon: 'pi pi-shield',
    routeName: 'admin-roles',
  },

  [NAV_KEYS.ADMIN_DEPARTMENTS]: {
    key: NAV_KEYS.ADMIN_DEPARTMENTS,
    label: 'Департаменты',
    icon: 'pi pi-building',
    routeName: 'admin-departments',
  },

  [NAV_KEYS.ADMIN_TEAMS]: {
    key: NAV_KEYS.ADMIN_TEAMS,
    label: 'Команды',
    icon: 'pi pi-users',
    routeName: 'admin-teams',
  },

  [NAV_KEYS.ADMIN_SKILLS]: {
    key: NAV_KEYS.ADMIN_SKILLS,
    label: 'Справочник навыков',
    icon: 'pi pi-book',
    routeName: 'admin-skills',
  },

  [NAV_KEYS.ADMIN_DEPARTMENT_SKILLS]: {
    key: NAV_KEYS.ADMIN_DEPARTMENT_SKILLS,
    label: 'Навыки департаментов',
    icon: 'pi pi-sitemap',
    routeName: 'admin-department-skills',
  },

  [NAV_KEYS.ADMIN_MENTOR_SKILLS]: {
    key: NAV_KEYS.ADMIN_MENTOR_SKILLS,
    label: 'Наставники и навыки',
    icon: 'pi pi-id-card',
    routeName: 'admin-mentor-skills',
  },

  [NAV_KEYS.ADMIN_MENTORING]: {
    key: NAV_KEYS.ADMIN_MENTORING,
    label: 'Нагрузка наставников',
    icon: 'pi pi-calendar',
    routeName: 'admin-mentoring',
  },

  [NAV_KEYS.ADMIN_DATABASE_BACKUPS]: {
    key: NAV_KEYS.ADMIN_DATABASE_BACKUPS,
    label: 'Резервные копии',
    icon: 'pi pi-database',
    routeName: 'admin-database-backups',
  },

  [NAV_KEYS.ADMIN_AI_USAGE]: {
    key: NAV_KEYS.ADMIN_AI_USAGE,
    label: 'Расход ИИ',
    icon: 'pi pi-chart-line',
    routeName: 'admin-ai-usage',
  },

  [NAV_KEYS.ADMIN_AI_SETTINGS]: {
    key: NAV_KEYS.ADMIN_AI_SETTINGS,
    label: 'Настройки ИИ',
    icon: 'pi pi-sliders-h',
    routeName: 'admin-ai-settings',
  },
})

/*
 * Sidebar описывается только через устойчивые destination keys.
 * Команды создания/изменения остаются контекстными действиями страниц.
 * label можно переопределить для конкретного workspace,
 * не меняя каноническое название destination/breadcrumb.
 */
export const WORKSPACE_NAVIGATION = Object.freeze({
  EMPLOYEE: [
    {
      key: 'learning',
      label: 'Обучение',
      items: [
        NAV_KEYS.HOME,
        NAV_KEYS.SKILLS,
        NAV_KEYS.RESULTS,
      ],
    },
    {
      key: 'account',
      label: 'Аккаунт',
      items: [
        NAV_KEYS.PROFILE,
      ],
    },
  ],

  MENTOR: [
    {
      key: 'learning',
      label: 'Обучение',
      items: [
        NAV_KEYS.HOME,
        {
          key: NAV_KEYS.SKILLS,
          label: 'Мои навыки',
        },
        NAV_KEYS.RESULTS,
        NAV_KEYS.MENTOR_REVIEW,
      ],
    },
    {
      key: 'content',
      label: 'Учебный контент',
      items: [
        NAV_KEYS.MENTOR_TOPICS,
        NAV_KEYS.MENTOR_QUESTIONS,
        NAV_KEYS.MENTOR_ARTICLES,
        NAV_KEYS.MENTOR_COURSES,
      ],
    },
    {
      key: 'workload',
      label: 'Нагрузка',
      items: [
        NAV_KEYS.MENTOR_WORKLOAD,
      ],
    },
    {
      key: 'account',
      label: 'Аккаунт',
      items: [
        NAV_KEYS.PROFILE,
      ],
    },
  ],

  ADMIN: [
    {
      key: 'overview',
      label: 'Обзор',
      items: [
        NAV_KEYS.HOME,
        NAV_KEYS.RESULTS,
        NAV_KEYS.MENTOR_REVIEW,
      ],
    },
    {
      key: 'org',
      label: 'Корпоративная структура',
      items: [
        NAV_KEYS.ADMIN_DEPARTMENTS,
        NAV_KEYS.ADMIN_TEAMS,
        NAV_KEYS.ADMIN_SKILLS,
      ],
    },
    {
      key: 'assignments',
      label: 'Назначения и нагрузка',
      items: [
        NAV_KEYS.ADMIN_DEPARTMENT_SKILLS,
        NAV_KEYS.ADMIN_MENTOR_SKILLS,
        NAV_KEYS.ADMIN_MENTORING,
      ],
    },
    {
      key: 'content',
      label: 'Учебный контент',
      items: [
        {
          key: NAV_KEYS.SKILLS,
          label: 'Доступные навыки',
        },
        NAV_KEYS.MENTOR_TOPICS,
        NAV_KEYS.MENTOR_QUESTIONS,
        NAV_KEYS.MENTOR_ARTICLES,
        NAV_KEYS.MENTOR_COURSES,
      ],
    },
    {
      key: 'access',
      label: 'Управление доступом',
      items: [
        NAV_KEYS.ADMIN_USERS,
        NAV_KEYS.ADMIN_ROLES,
      ],
    },
    {
      key: 'system',
      label: 'Система',
      items: [
        NAV_KEYS.ADMIN_DATABASE_BACKUPS,
        NAV_KEYS.ADMIN_AI_USAGE,
        NAV_KEYS.ADMIN_AI_SETTINGS,
      ],
    },
    {
      key: 'account',
      label: 'Аккаунт',
      items: [
        NAV_KEYS.PROFILE,
      ],
    },
  ],
})

/*
 * Entity descriptors нужны для deep breadcrumbs.
 * contextLabel/contextId позволяют странице подставить уже загруженное
 * человекочитаемое имя, но resolver умеет работать и без него.
 */
export const BREADCRUMB_ENTITIES = Object.freeze({
  skill: {
    key: 'skill',
    contextLabel: 'skillName',
    contextId: 'skillId',
    routeParam: 'skillId',
    routeQuery: 'skillId',
    fallbackLabel: 'Навык',
    routeName: 'skill-details',
    routeParamName: 'skillId',
  },

  article: {
    key: 'article',
    contextLabel: 'articleTitle',
    contextId: 'articleId',
    routeParam: 'articleId',
    routeQuery: 'articleId',
    fallbackLabel: 'Статья',
    routeName: 'article-details',
    routeParamName: 'articleId',
  },

  assessment: {
    key: 'assessment',
    contextLabel: 'assessmentTitle',
    contextId: 'assessmentId',
    routeParam: 'assessmentId',
    routeQuery: 'assessmentId',
    fallbackLabel: 'Ассессмент',
    routeName: 'assessment',
    routeParamName: 'assessmentId',
  },
})

/*
 * Breadcrumb config использует те же destination keys, что и Sidebar.
 * Динамический контекст можно передавать в resolveBreadcrumbs(route, context).
 */
export const BREADCRUMB_CONFIG = Object.freeze({
  home: [
    { destination: NAV_KEYS.HOME },
  ],

  profile: [
    { destination: NAV_KEYS.PROFILE },
  ],

  skills: [
    { destination: NAV_KEYS.SKILLS },
  ],

  'skill-details': [
    {
      destination: NAV_KEYS.SKILLS,
      preserveQuery: ['departmentId'],
    },
    {
      entity: 'skill',
      preserveQuery: ['departmentId'],
    },
  ],

  'skill-articles': [
    {
      destination: NAV_KEYS.SKILLS,
      preserveQuery: ['departmentId'],
    },
    {
      entity: 'skill',
      preserveQuery: ['departmentId'],
    },
    {
      key: 'articles',
      label: 'Статьи',
      routeName: 'skill-articles',
      paramsFrom: ['skillId'],
      requires: ['skillId'],
      preserveQuery: ['departmentId'],
    },
  ],

  'article-details': [
    {
      destination: NAV_KEYS.SKILLS,
      preserveQuery: ['departmentId'],
    },
    {
      entity: 'skill',
      optional: true,
      preserveQuery: ['departmentId'],
    },
    {
      key: 'articles',
      label: 'Статьи',
      routeName: 'skill-articles',
      paramsFrom: ['skillId'],
      requires: ['skillId'],
      optional: true,
      preserveQuery: ['departmentId'],
    },
    {
      entity: 'article',
    },
  ],

  assessment: [
    {
      destination: NAV_KEYS.SKILLS,
      preserveQuery: ['departmentId'],
    },
    {
      entity: 'skill',
      optional: true,
      preserveQuery: ['departmentId'],
    },
    {
      key: 'articles',
      label: 'Статьи',
      routeName: 'skill-articles',
      paramsFrom: ['skillId'],
      requires: ['skillId'],
      optional: true,
      preserveQuery: ['departmentId'],
    },
    {
      entity: 'article',
      optional: true,
    },
    {
      entity: 'assessment',
    },
  ],

  results: [
    { destination: NAV_KEYS.RESULTS },
  ],

  'mentor-questions': [
    { destination: NAV_KEYS.MENTOR_QUESTIONS },
  ],

  'mentor-assessment-create': [
    { destination: NAV_KEYS.MENTOR_QUESTIONS },
    { destination: NAV_KEYS.MENTOR_ASSESSMENT_CREATE },
  ],

  'mentor-articles': [
    { destination: NAV_KEYS.MENTOR_ARTICLES },
  ],

  'mentor-article-presentation': [
    { destination: NAV_KEYS.MENTOR_ARTICLES },
    {
      key: 'presentation',
      label: 'Презентация',
      routeName: 'mentor-article-presentation',
      paramsFrom: ['articleId'],
      requires: ['articleId'],
    },
  ],

  'mentor-topics': [
    { destination: NAV_KEYS.MENTOR_TOPICS },
  ],

  'mentor-courses': [
    { destination: NAV_KEYS.MENTOR_COURSES },
  ],

  'mentor-workload': [
    { destination: NAV_KEYS.MENTOR_WORKLOAD },
  ],

  'mentor-review': [
    { destination: NAV_KEYS.MENTOR_REVIEW },
  ],

  'admin-users': [
    { destination: NAV_KEYS.ADMIN_USERS },
  ],

  'admin-roles': [
    { destination: NAV_KEYS.ADMIN_ROLES },
  ],

  'admin-departments': [
    { destination: NAV_KEYS.ADMIN_DEPARTMENTS },
  ],

  'admin-teams': [
    { destination: NAV_KEYS.ADMIN_TEAMS },
  ],

  'admin-skills': [
    { destination: NAV_KEYS.ADMIN_SKILLS },
  ],

  'admin-department-skills': [
    { destination: NAV_KEYS.ADMIN_DEPARTMENT_SKILLS },
  ],

  'admin-mentor-skills': [
    { destination: NAV_KEYS.ADMIN_MENTOR_SKILLS },
  ],

  'admin-mentoring': [
    { destination: NAV_KEYS.ADMIN_MENTORING },
  ],

  'admin-database-backups': [
    { destination: NAV_KEYS.ADMIN_DATABASE_BACKUPS },
  ],

  'admin-ai-usage': [
    { destination: NAV_KEYS.ADMIN_AI_USAGE },
  ],

  'admin-ai-settings': [
    { destination: NAV_KEYS.ADMIN_AI_SETTINGS },
  ],
})
