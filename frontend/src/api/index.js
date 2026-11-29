export {
  default as http,
  authHttp,
  configureHttpAuth,
  setAccessTokenProvider,
} from './http'

export {
  apiErrorCode,
  apiErrorStatus,
  apiRetryAfterSeconds,
  getApiErrorMessage,
  isApiBadRequest,
  isApiConflict,
  isApiForbidden,
  isApiNetworkError,
  isApiNotFound,
  isApiRateLimited,
  isApiTimeout,
  isApiUnauthorized,
  isApiUnprocessable,
  normalizeApiError,
} from './error'

export {
  API_ERROR_CODES,
  apiErrorCodeMessage,
} from './errorCodes'

export { authApi } from './auth.api'
export { usersApi } from './users.api'
export { rolesApi } from './roles.api'
export { departmentsApi } from './departments.api'
export { teamsApi } from './teams.api'
export { skillsApi } from './skills.api'
export { membershipsApi } from './memberships.api'
export { mentoringApi } from './mentoring.api'
export { articlesApi } from './articles.api'
export { topicsApi } from './topics.api'
export { coursesApi } from './courses.api'
export { questionsApi } from './questions.api'
export { assessmentsApi } from './assessments.api'
export { resultsApi } from './results.api'
export { learningApi } from './learning.api'
export { databaseBackupsApi } from './databaseBackups.api'
export { aiApi } from './ai.api'
