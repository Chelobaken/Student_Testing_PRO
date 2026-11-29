import {
  computed,
  ref,
} from 'vue'

import {
  coursesApi,
  getApiErrorMessage,
  articlesApi,
  mentoringApi,
} from '@/api'

import {
  hidesAllArticles,
  employeeArticleSource,
} from '@/utils/courseVersionAccess'

import {
  useOverlayForm,
} from '@/components/ui'

import {
  listFromResponse,
  uniqueNumbers,
} from '@/utils/apiData'

import {
  isAssignableMentorMembership,
} from '@/utils/mentorMembershipEligibility'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

import {
  ADMIN_MENTORING_STATUS_LABELS as STATUS_LABELS,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentsData'

export const ADMIN_MENTORING_MAX_HOURS_PER_WEEK = 9999.99

export function useAdminMentoringAssignmentEditor({
  context,
  assignments,
  teams,
  mentorMemberships,
  loadTypes,
  membershipById,
  mentorMembershipLabel,
} = {}) {
  const courseVersionsRequest = createLatestRequestGuard()

  const assignmentFormError = ref('')
  const teamSearchQuery = ref('')
  const courseVersionChoices = ref([])
  const loadingCourseVersions = ref(false)
  // versionId → число статей (null — неизвестно); назначения статей редактируемой нагрузки.
  const courseVersionArticleCounts = ref(new Map())
  const editedArticleAssignments = ref([])

  const {
    form: assignmentForm,
    model: assignmentDrawerModel,
    isCreate: assignmentIsCreate,
    saving: assignmentSaving,
    confirmCloseVisible: assignmentCloseConfirmVisible,
    openCreate: openCreateAssignmentForm,
    openEdit: openEditAssignmentForm,
    requestClose: requestCloseAssignmentDrawer,
    discardAndClose: discardAssignmentAndClose,
    continueEditing: continueAssignmentEditing,
    beginSaving: beginAssignmentSaving,
    finishSaving: finishAssignmentSaving,
    failSaving: failAssignmentSaving,
  } = useOverlayForm({
    createDefault: () => ({
      id: null,
      skillId: '',
      skillMembershipId: '',
      teamId: '',
      teamIds: [],
      loadTypeId: '',
      courseVersionId: '',
      period: context.period,
      level: context.level,
      planYear: context.planYear,
      hoursPerWeek: '',
      status: '1',
      notes: '',
    }),
    mapEntity: (assignment) => {
      const membership = membershipById(
        assignment?.skillMembershipId
      )

      return {
        id: assignment?.id ?? null,
        skillId: membership?.skillId
          ? String(membership.skillId)
          : '',
        skillMembershipId:
          assignment?.skillMembershipId
            ? String(assignment.skillMembershipId)
            : '',
        teamId: assignment?.teamId
          ? String(assignment.teamId)
          : '',
        teamIds: [],
        loadTypeId: assignment?.loadTypeId
          ? String(assignment.loadTypeId)
          : '',
        courseVersionId:
          assignment?.courseVersionId
            ? String(assignment.courseVersionId)
            : '',
        period: String(
          assignment?.period ?? context.period
        ),
        level: String(
          assignment?.level ?? context.level
        ),
        planYear: String(
          assignment?.planYear ?? context.planYear
        ),
        hoursPerWeek:
          assignment?.hoursPerWeek ?? '',
        status: String(
          assignment?.status ?? 1
        ),
        notes: assignment?.notes ?? '',
      }
    },
  })

  const assignmentDrawerTitle = computed(() => {
    return assignmentIsCreate.value
      ? 'Новое назначение нагрузки'
      : 'Изменение нагрузки наставников'
  })

  const mentorOptionsForForm = computed(() => {
    const skillId = Number(
      assignmentForm.skillId
    )
    const currentMembershipId = Number(
      assignmentForm.skillMembershipId
    )

    if (!skillId) {
      return []
    }

    return mentorMemberships.value
      .filter((membership) => (
        Number(membership.skillId) === skillId &&
        (
          isAssignableMentorMembership(
            membership
          ) ||
          Number(membership.id) ===
            currentMembershipId
        )
      ))
      .map((membership) => ({
        value: String(membership.id),
        label: mentorMembershipLabel(
          membership
        ),
        disabled:
          !isAssignableMentorMembership(
            membership
          ) &&
          Number(membership.id) !==
            currentMembershipId,
      }))
      .sort((left, right) =>
        left.label.localeCompare(
          right.label,
          'ru'
        )
      )
  })

  const filteredTeamsForCreate = computed(() => {
    const query = teamSearchQuery.value
      .trim()
      .toLocaleLowerCase('ru-RU')

    return teams.value.filter((team) => {
      if (!query) {
        return true
      }

      return [
        team.name,
        team.code,
      ]
        .filter(Boolean)
        .join(' ')
        .toLocaleLowerCase('ru-RU')
        .includes(query)
    })
  })

  const courseVersionOptions = computed(() => {
    const options = [
      {
        value: '',
        label: 'Без версии курса',
      },
    ]

    courseVersionChoices.value.forEach(
      (item) => {
        const count = courseVersionArticleCounts.value.get(Number(item.id))
        options.push({
          value: String(item.id),
          label: count === undefined || count === null
            ? item.label
            : `${item.label} · статей: ${count}`,
        })
      }
    )

    const currentId = String(
      assignmentForm.courseVersionId ?? ''
    )

    if (
      currentId &&
      !options.some(
        (item) => item.value === currentId
      )
    ) {
      options.push({
        value: currentId,
        label: 'Текущая версия курса (не найдена в доступных)',
      })
    }

    return options
  })

  function normalizedAssignmentTerm(form = assignmentForm) {
    return {
      skillId: Number(form.skillId),
      level: Number(form.level),
      period: Number(form.period),
      planYear: Number(form.planYear),
    }
  }

  function assignmentConflictForTeam(
    teamId,
    form = assignmentForm
  ) {
    const term = normalizedAssignmentTerm(
      form
    )

    if (
      !term.skillId ||
      !term.level ||
      !term.period ||
      !term.planYear
    ) {
      return null
    }

    return assignments.value.find(
      (assignment) => {
        if (
          Number(assignment.id) ===
          Number(form.id)
        ) {
          return false
        }

        const membership = membershipById(
          assignment.skillMembershipId
        )

        return (
          Number(membership?.skillId) ===
            term.skillId &&
          Number(assignment.teamId) ===
            Number(teamId) &&
          Number(assignment.level) ===
            term.level &&
          Number(assignment.period) ===
            term.period &&
          Number(assignment.planYear) ===
            term.planYear
        )
      }
    ) ?? null
  }

  function teamHasConflict(teamId) {
    return Boolean(
      assignmentConflictForTeam(teamId)
    )
  }

  function teamConflictDescription(teamId) {
    const conflict = assignmentConflictForTeam(
      teamId
    )

    if (!conflict) {
      return ''
    }

    return `Для этого навыка в выбранном периоде нагрузка уже назначена.`
  }

  function assignmentValidationMessage() {
    const skillId = Number(
      assignmentForm.skillId
    )
    const membershipId = Number(
      assignmentForm.skillMembershipId
    )
    const loadTypeId = Number(
      assignmentForm.loadTypeId
    )
    const level = Number(
      assignmentForm.level
    )
    const period = Number(
      assignmentForm.period
    )
    const planYear = Number(
      assignmentForm.planYear
    )
    const hours = Number(
      assignmentForm.hoursPerWeek
    )
    const status = Number(
      assignmentForm.status
    )
    const notes = String(
      assignmentForm.notes ?? ''
    )

    if (!skillId) {
      return 'Выберите навык.'
    }

    if (!membershipId) {
      return 'Выберите наставника.'
    }

    const membership = membershipById(
      membershipId
    )

    if (
      !membership ||
      Number(membership.skillId) !== skillId
    ) {
      return 'Выбранный наставник больше не связан с этим навыком.'
    }

    if (assignmentIsCreate.value) {
      const teamIds = uniqueNumbers(
        assignmentForm.teamIds
      )

      if (!teamIds.length) {
        return 'Выберите хотя бы одну команду.'
      }

      if (
        teamIds.some(
          (teamId) =>
            assignmentConflictForTeam(
              teamId
            )
        )
      ) {
        return 'Для одной из выбранных команд уже существует нагрузка по этому навыку и периоду.'
      }
    } else {
      const teamId = Number(
        assignmentForm.teamId
      )

      if (!teamId) {
        return 'Выберите команду.'
      }

      if (
        assignmentConflictForTeam(
          teamId
        )
      ) {
        return 'Для выбранной команды уже существует другая нагрузка по этому навыку и периоду.'
      }
    }

    if (!loadTypeId) {
      return 'Выберите тип нагрузки.'
    }

    if (!loadTypes.value.some(
      (item) =>
        Number(item.id) === loadTypeId
    )) {
      return 'Выбранный тип нагрузки больше не существует.'
    }

    if (!Number.isInteger(level) || level < 1) {
      return 'Курс должен быть положительным целым числом.'
    }

    if (![1, 2].includes(period)) {
      return 'Период должен быть 1 или 2.'
    }

    if (!Number.isInteger(planYear) || planYear < 2000) {
      return 'Плановый год должен быть не меньше 2000.'
    }

    if (!Number.isFinite(hours) || hours < 0) {
      return 'Часы в неделю должны быть неотрицательным числом.'
    }

    if (hours > ADMIN_MENTORING_MAX_HOURS_PER_WEEK) {
      return `Часы в неделю не могут превышать ${ADMIN_MENTORING_MAX_HOURS_PER_WEEK}.`
    }

    if (!Object.hasOwn(STATUS_LABELS, status)) {
      return 'Выберите корректный статус назначения.'
    }

    if (notes.length > 1000) {
      return 'Примечание не может быть длиннее 1000 символов.'
    }

    return ''
  }

  function openCreateAssignment() {
    assignmentFormError.value = ''
    teamSearchQuery.value = ''
    courseVersionChoices.value = []

    openCreateAssignmentForm({
      period: context.period,
      level: context.level,
      planYear: context.planYear,
    })
  }

  async function openEditAssignment(
    assignment
  ) {
    assignmentFormError.value = ''
    teamSearchQuery.value = ''
    courseVersionChoices.value = []
    openEditAssignmentForm(assignment)
    editedArticleAssignments.value = []
    mentoringApi
      .getArticleAssignments({ mentoringAssignmentId: assignment.id })
      .then((response) => {
        if (Number(assignmentForm.id) === Number(assignment.id)) {
          editedArticleAssignments.value = listFromResponse(response)
        }
      })
      .catch(() => {})
    await loadCourseVersionsForForm()
  }

  function onAssignmentSkillChange() {
    const membership = membershipById(
      assignmentForm.skillMembershipId
    )

    if (
      membership &&
      Number(membership.skillId) !==
        Number(assignmentForm.skillId)
    ) {
      assignmentForm.skillMembershipId = ''
    }

    assignmentForm.courseVersionId = ''
    courseVersionChoices.value = []
    assignmentFormError.value = ''
  }

  async function onAssignmentMentorChange() {
    assignmentForm.courseVersionId = ''
    assignmentFormError.value = ''
    await loadCourseVersionsForForm()
  }

  async function loadCourseVersionsForForm() {
    const requestId = courseVersionsRequest.begin()
    const membership = membershipById(
      assignmentForm.skillMembershipId
    )
    const skillId = Number(
      assignmentForm.skillId
    )

    courseVersionChoices.value = []

    if (
      !membership ||
      !skillId ||
      Number(membership.skillId) !== skillId
    ) {
      loadingCourseVersions.value = false
      return
    }

    loadingCourseVersions.value = true

    try {
      const templatesResponse =
        await coursesApi.getTemplates({
          skillId,
          authorPersonId: Number(
            membership.personId
          ),
        })

      if (
        !courseVersionsRequest.isCurrent(
          requestId
        )
      ) {
        return
      }

      const templates = listFromResponse(
        templatesResponse
      )

      const versionResponses =
        await Promise.all(
          templates.map((template) =>
            coursesApi
              .getVersions(template.id)
              .then((response) => ({
                template,
                versions:
                  listFromResponse(response),
              }))
          )
        )

      if (
        !courseVersionsRequest.isCurrent(
          requestId
        )
      ) {
        return
      }

      courseVersionChoices.value =
        versionResponses
          .flatMap(({ template, versions }) =>
            versions.map((version) => ({
              ...version,
              label:
                `${template.name} · ` +
                `версия ${version.versionNumber}` +
                (version.title
                  ? ` · ${version.title}`
                  : '') +
                (version.published
                  ? ' · опубликована'
                  : ' · черновик'),
            }))
          )
          .sort(
            (left, right) =>
              left.label.localeCompare(
                right.label,
                'ru'
              )
          )
      // Пустая выданная версия «закрывает» сотрудникам статьи навыка —
      // число статей показываем рядом с выбором версии.
      const counts = await Promise.all(
        courseVersionChoices.value.map((version) =>
          articlesApi
            .getAll({ courseVersionId: version.id })
            .then((response) => listFromResponse(response).length)
            .catch(() => null)
        )
      )

      if (courseVersionsRequest.isCurrent(requestId)) {
        courseVersionArticleCounts.value = new Map(
          courseVersionChoices.value.map((version, index) => [Number(version.id), counts[index]])
        )
      }
    } catch (error) {
      if (
        courseVersionsRequest.isCurrent(
          requestId
        )
      ) {
        assignmentFormError.value =
          getApiErrorMessage(
            error,
            'Не удалось загрузить версии курса для выбранного наставника.'
          )
      }
    } finally {
      if (
        courseVersionsRequest.isCurrent(
          requestId
        )
      ) {
        loadingCourseVersions.value = false
      }
    }
  }

  /** Что увидят сотрудники с выбранной версией курса (правила PublicLearningRestController). */
  const courseVersionWarning = computed(() => {
    const versionId = Number(assignmentForm.courseVersionId)

    if (!versionId) {
      return null
    }

    const source = employeeArticleSource({
      courseVersionId: versionId,
      articleAssignments: assignmentForm.id ? editedArticleAssignments.value : [],
      versionArticleCount: courseVersionArticleCounts.value.get(versionId) ?? null,
    })

    if (source.kind === 'assigned') {
      return {
        variant: 'info',
        message: `У нагрузки отдельно назначены статьи (${source.count}) — сотрудники видят только их; версия курса влияет на ассессменты, назначенные на версию.`,
      }
    }

    if (hidesAllArticles(source)) {
      return {
        variant: 'warning',
        message: 'В этой версии нет статей. Пока наставник не добавит статьи в версию, сотрудники команды не увидят статей навыка: при выбранной версии показываются только её статьи.',
      }
    }

    return null
  })

  function assignmentPayload(teamId, form = assignmentForm) {
    return {
      skillMembershipId: Number(
        form.skillMembershipId
      ),
      teamId: Number(teamId),
      loadTypeId: Number(
        form.loadTypeId
      ),
      courseVersionId:
        form.courseVersionId
          ? Number(
              form.courseVersionId
            )
          : null,
      period: Number(
        form.period
      ),
      level: Number(
        form.level
      ),
      planYear: Number(
        form.planYear
      ),
      hoursPerWeek: Number(
        form.hoursPerWeek
      ),
      status: Number(
        form.status
      ),
      notes:
        String(
          form.notes ?? ''
        ).trim() || null,
    }
  }

  return {
    assignmentForm,
    assignmentDrawerModel,
    assignmentIsCreate,
    assignmentSaving,
    assignmentCloseConfirmVisible,
    assignmentFormError,
    teamSearchQuery,
    courseVersionChoices,
    loadingCourseVersions,
    assignmentDrawerTitle,
    mentorOptionsForForm,
    filteredTeamsForCreate,
    courseVersionOptions,
    courseVersionWarning,
    assignmentConflictForTeam,
    teamHasConflict,
    teamConflictDescription,
    assignmentValidationMessage,
    openCreateAssignment,
    openEditAssignment,
    onAssignmentSkillChange,
    onAssignmentMentorChange,
    loadCourseVersionsForForm,
    assignmentPayload,
    requestCloseAssignmentDrawer,
    discardAssignmentAndClose,
    continueAssignmentEditing,
    beginAssignmentSaving,
    finishAssignmentSaving,
    failAssignmentSaving,
  }
}
