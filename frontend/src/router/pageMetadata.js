const APP_NAME = 'Skill Check PRO'

const PAGE_TITLES = Object.freeze({
  home: 'Главная',
  profile: 'Профиль',
  skills: 'Навыки',
  'skill-details': 'Навык',
  'skill-articles': 'Статьи навыка',
  'article-details': 'Статья',
  assessment: 'Прохождение ассессмента',
  results: 'Результаты',

  'mentor-questions': 'Вопросы',
  'mentor-assessment-create': 'Создание ассессмента',
  'mentor-articles': 'Статьи',
  'mentor-topics': 'Темы навыка',
  'mentor-courses': 'Шаблоны курса',
  'mentor-workload': 'Моя нагрузка',
  'mentor-review': 'Проверка ответов',
  'mentor-article-presentation': 'Презентация по статье',

  'admin-users': 'Пользователи',
  'admin-roles': 'Роли и права',
  'admin-departments': 'Департаменты',
  'admin-teams': 'Команды',
  'admin-skills': 'Справочник навыков',
  'admin-department-skills': 'Навыки департаментов',
  'admin-mentor-skills': 'Наставники и навыки',
  'admin-mentoring': 'Нагрузка наставников',
  'admin-database-backups': 'Резервные копии',
  'admin-ai-usage': 'Расход ИИ',
  'admin-ai-settings': 'Настройки ИИ',

  about: 'О приложении',
  login: 'Вход',
  register: 'Регистрация',
  'account-pending': 'Доступ к аккаунту',
  'auth-required': 'Требуется вход',
  forbidden: 'Доступ запрещён',
  'not-found': 'Страница не найдена',

  'overlay-components-preview': 'Overlay Components Preview',
  'ui-components-preview': 'UI Components Preview',
  'primevue-preview': 'PrimeVue Preview',
  'ui-showcase': 'UI Showcase',
})

export function getDocumentTitle(routeName) {
  const pageTitle = PAGE_TITLES[String(routeName ?? '')]

  return pageTitle
    ? `${pageTitle} — ${APP_NAME}`
    : APP_NAME
}

export { APP_NAME }
