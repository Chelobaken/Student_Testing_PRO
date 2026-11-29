/*
 * Реальные роли backend:
 *
 * USER    — базовый авторизованный пользователь без доступа к рабочим разделам
 * EMPLOYEE — сотрудник
 * MENTOR — наставник
 * ADMIN   — администратор
 */
/*
 * Роли, которые дают доступ к рабочей части приложения.
 * Одной роли недостаточно: frontend также требует привязанный personId.
 */
export const WORKSPACE_ROLES = Object.freeze([
  'EMPLOYEE',
  'MENTOR',
  'ADMIN',
])

/*
 * Общие учебные страницы с ролевой логикой внутри view.
 *
 * /skills и /results умеют работать отдельно для
 * EMPLOYEE / MENTOR / ADMIN и не являются прямым
 * employee-only public-learning flow.
 */
export const LEARNING_ROLES = Object.freeze([
  'EMPLOYEE',
  'MENTOR',
  'ADMIN',
])

/*
 * Маршруты, построенные исключительно на
 * /api/v1/public/learning/**.
 *
 * Backend формирует для них employeeLearningContext,
 * поэтому одного articles.read/assessments.take недостаточно:
 * пользователь должен иметь корпоративный контекст.
 */
export const EMPLOYEE_LEARNING_ROLES = Object.freeze([
  'EMPLOYEE',
])

/*
 * Непосредственное прохождение ассессмента также является
 * частью employee-only /public/learning/** flow.
 */
export const ASSESSMENT_TAKER_ROLES = Object.freeze([
  'EMPLOYEE',
])

export const MENTOR_ROLES = Object.freeze([
  'MENTOR',
  'ADMIN',
])

export const ADMIN_ROLES = Object.freeze([
  'ADMIN',
])
