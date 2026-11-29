import { ref } from 'vue'

/**
 * Filter state for ResultsView. The view still owns option reads, result reads,
 * and the AbortController guards; this composable only manages the cascading
 * choices and the params derived from those choices.
 */
export function useResultsFilters() {
  const skills = ref([])
  const articles = ref([])
  const assessments = ref([])
  const teams = ref([])
  const employees = ref([])

  const skillId = ref('')
  const articleId = ref('')
  const assessmentId = ref('')
  const teamId = ref('')
  const employeeId = ref('')

  function skillLabel(skill) {
    return (
      skill.name ||
      'Навык без названия'
    )
  }

  function articleLabel(article) {
    const ordinal =
      article.ordinal ??
      '—'

    const title =
      article.title ||
      'Статья без названия'

    if (
      !article.courseName &&
      article.versionNumber == null
    ) {
      return `${ordinal}. ${title}`
    }

    const course =
      article.courseName ||
      'курс не указан'

    const version =
      article.versionNumber ??
      '—'

    return (
      `${ordinal}. ${title} ` +
      `(${course}, v${version})`
    )
  }

  function assessmentLabel(assessment) {
    return (
      assessment.title ||
      'Ассессмент без названия'
    )
  }

  function teamLabel(team) {
    return (
      team.name ||
      team.code ||
      'Команда без названия'
    )
  }

  function employeeLabel(employee) {
    return (
      employee.fullName ||
      'Сотрудник без имени'
    )
  }

  function employeeAssessmentOptionsFromData(data) {
    const source =
      Array.isArray(data?.attempts)
        ? data.attempts
        : []

    const unique = new Map()

    source.forEach((attempt) => {
      const id =
        Number(attempt.assessmentId)

      if (
        !Number.isInteger(id) ||
        id <= 0 ||
        unique.has(id)
      ) {
        return
      }

      unique.set(id, {
        id,
        title:
          attempt.assessmentName ||
          'Ассессмент без названия',
      })
    })

    return Array.from(
      unique.values()
    ).sort(
      (left, right) =>
        String(left.title).localeCompare(
          String(right.title),
          'ru',
          {
            sensitivity: 'base',
          }
        )
    )
  }

  function selectedEmployeeAssessmentIsValid() {
    if (!assessmentId.value) {
      return true
    }

    return assessments.value.some(
      (assessment) =>
        String(assessment.id) ===
        String(assessmentId.value)
    )
  }

  function resetAfterSkill() {
    articleId.value = ''
    assessmentId.value = ''
    teamId.value = ''
    employeeId.value = ''

    articles.value = []
    assessments.value = []
    teams.value = []
    employees.value = []
  }

  function resetAfterArticle() {
    assessmentId.value = ''
    teamId.value = ''
    employeeId.value = ''

    assessments.value = []
    teams.value = []
    employees.value = []
  }

  function resetAfterAssessment() {
    teamId.value = ''
    employeeId.value = ''

    teams.value = []
    employees.value = []
  }

  function resetAfterTeam() {
    employeeId.value = ''
    employees.value = []
  }

  function mentorParams() {
    const params = {}

    if (skillId.value) {
      params.skillId =
        skillId.value
    }

    if (articleId.value) {
      params.articleId =
        articleId.value
    }

    if (assessmentId.value) {
      params.assessmentId =
        assessmentId.value
    }

    if (teamId.value) {
      params.teamId =
        teamId.value
    }

    if (employeeId.value) {
      params.employeeId =
        employeeId.value
    }

    return params
  }

  function employeeParams() {
    const params = {}

    if (skillId.value) {
      params.skillId =
        skillId.value
    }

    if (assessmentId.value) {
      params.assessmentId =
        assessmentId.value
    }

    return params
  }

  function resetEmployeeSkill() {
    assessmentId.value = ''
    assessments.value = []
  }

  function setEmployeeAssessmentOptions(data) {
    assessments.value = employeeAssessmentOptionsFromData(data)
  }

  function resetInvalidEmployeeAssessment() {
    assessmentId.value = ''
  }

  return {
    skills,
    articles,
    assessments,
    teams,
    employees,
    skillId,
    articleId,
    assessmentId,
    teamId,
    employeeId,
    skillLabel,
    articleLabel,
    assessmentLabel,
    teamLabel,
    employeeLabel,
    resetAfterSkill,
    resetAfterArticle,
    resetAfterAssessment,
    resetAfterTeam,
    resetEmployeeSkill,
    resetInvalidEmployeeAssessment,
    setEmployeeAssessmentOptions,
    selectedEmployeeAssessmentIsValid,
    mentorParams,
    employeeParams,
  }
}
