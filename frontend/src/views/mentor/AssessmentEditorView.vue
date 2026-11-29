<script setup>
import {
  computed,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from 'vue'

import {
  useRoute,
} from 'vue-router'

import {
  getApiErrorMessage,
  teamsApi,
  questionsApi,
  mentoringApi,
  topicsApi,
} from '@/api'

import {
  UiAlert,
  UiButton,
  UiCard,
  UiCheckbox,
  UiEmptyState,
  UiLoadingState,
  UiInput,
  UiRadio,
  UiSelect,
  UiTextarea,
  UiUnsavedChangesConfirm,
} from '@/components/ui'

import MentorPageShell from '@/components/mentor/MentorPageShell.vue'

import {
  useSkillCourseVersions,
} from '@/composables/course-templates/useSkillCourseVersions'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  useMentorSkills,
} from '@/composables/mentor/useMentorSkills'

import {
  useUnsavedNavigationGuard,
} from '@/composables/shared/useUnsavedNavigationGuard'

import {
  useAssessmentEditorState,
} from '@/composables/assessments/useAssessmentEditorState'

import {
  useAssessmentEditorSaveFlow,
} from '@/composables/assessments/useAssessmentEditorSaveFlow'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

import {
  getSharedLearningContextCache,
  REFERENCE_TTL_MS,
} from '@/utils/learningContextCache'

const route = useRoute()
const authStore = useAuthStore()

const assignmentTarget = ref('teams')
const selectedCourseVersionId = ref('')

const {
  loadingSkills,
  selectedMembershipId,
  selectedSkillId,
  selectedMembership,
  membershipOptions,
  ensureSelectedMembershipActive,
  loadMentorSkills,
} = useMentorSkills()

const topics = ref([])
const selectedTopicId = ref('')
const teamTargets = ref([])
const selectedTeamIds = ref([])
const questions = ref([])

const loadingContext = ref(false)
const loadingQuestions = ref(false)
const initialized = ref(false)
const questionPreviewOpen = ref(false)

const contextRequest = createAbortableRequestGuard()
const questionsRequest = createAbortableRequestGuard()

const notice = ref({
  type: 'info',
  message: '',
})

const {
  form,
  editorDirty,
  statusOptions,
  topicOptions,
  activeQuestions,
  ruleSummary,
  questionTypeLabel,
  setDefaultDates,
  routeQuery,
  validationError,
  markEditorClean,
  markInitialContextClean,
} = useAssessmentEditorState({
  selectedMembershipId,
  selectedSkillId,
  selectedMembership,
  selectedTopicId,
  selectedTeamIds,
  assignmentTarget,
  selectedCourseVersionId,
  topics,
  questions,
})

const {
  courseVersions,
  loadingCourseVersions,
  loadCourseVersions,
  courseVersionById,
} = useSkillCourseVersions({
  selectedSkillId,
  selectedMembership,
  authStore,
})

const courseVersionOptions = computed(() => courseVersions.value.map((version) => ({
  value: String(version.id),
  label: `${version.label} — ${version.description}`,
})))

const {
  confirmVisible:
    navigationConfirmVisible,
  continueEditing:
    continueNavigationEditing,
  discardAndNavigate,
} = useUnsavedNavigationGuard(
  editorDirty
)

async function buildTeamTargets(assignments) {
  const activeAssignments =
    assignments.filter(
      (item) =>
        Number(item.status) === 1
    )

  const teamIds = [
    ...new Set(
      activeAssignments
        .map(
          (item) =>
            Number(item.teamId)
        )
        .filter(Boolean)
    ),
  ]

  if (!teamIds.length) {
    return []
  }

  const cache =
    getSharedLearningContextCache(
      authStore
    )

  const teams =
    await Promise.all(
      teamIds.map(
        async (teamId) => {
          const loadTeam = async () =>
            (
              await teamsApi.getById(
                teamId
              )
            ).data

          return cache
            ? cache.load(
                `team:${teamId}`,
                loadTeam,
                {
                  ttlMs:
                    REFERENCE_TTL_MS,
                }
              )
            : loadTeam()
        }
      )
    )

  const teamsById = new Map(
    teams
      .filter(Boolean)
      .map(
        (team) => [
          Number(team.id),
          team,
        ]
      )
  )

  return teamIds
    .map((teamId) => {
      const related =
        activeAssignments.filter(
          (item) =>
            Number(item.teamId) ===
            Number(teamId)
        )

      const team =
        teamsById.get(
          Number(teamId)
        )

      return {
        teamId,
        teamName:
          team?.name ??
          'Команда без названия',
        assignmentIds: [
          ...new Set(
            related.map(
              (item) =>
                Number(item.id)
            )
          ),
        ],
      }
    })
    .sort(
      (left, right) =>
        String(left.teamName)
          .localeCompare(
            String(right.teamName),
            'ru'
          )
    )
}

async function loadSkillContext() {
  const {
    requestId,
    signal,
  } = contextRequest.begin()

  questionsRequest.invalidate()
  loadingQuestions.value = false

  topics.value = []
  selectedTopicId.value = ''
  teamTargets.value = []
  selectedTeamIds.value = []
  selectedCourseVersionId.value = ''
  questions.value = []
  loadCourseVersions()

  const membershipId = Number(
    selectedMembership.value?.id ?? 0
  )

  if (!membershipId) {
    loadingContext.value = false
    return
  }

  loadingContext.value = true

  try {
    const [topicsResponse, assignmentsResponse] =
      await Promise.all([
        topicsApi.getAll(
          {
            skillMembershipId:
              membershipId,
          },
          { signal }
        ),
        mentoringApi.getAssignments(
          {
            skillMembershipId:
              membershipId,
            status: 1,
          },
          { signal }
        ),
      ])

    const nextTopics =
      listFromResponse(topicsResponse)
        .sort(
          (left, right) =>
            Number(left.ordinal ?? 0) -
            Number(right.ordinal ?? 0)
        )

    const nextTeamTargets =
      await buildTeamTargets(
        listFromResponse(
          assignmentsResponse
        )
      )

    if (
      !contextRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    topics.value = nextTopics
    teamTargets.value =
      nextTeamTargets
    selectedTeamIds.value = []

    const preferredTopicId =
      route.query.topicId

    if (
      preferredTopicId &&
      nextTopics.some(
        (item) =>
          String(item.id) ===
          String(preferredTopicId)
      )
    ) {
      selectedTopicId.value =
        String(preferredTopicId)
    } else if (
      nextTopics.length === 1
    ) {
      selectedTopicId.value =
        String(nextTopics[0].id)
    }
  } catch (error) {
    if (
      !contextRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    notice.value = {
      type: 'danger',
      message: getApiErrorMessage(
        error,
        'Не удалось загрузить контекст ассессмента'
      ),
    }
  } finally {
    if (
      contextRequest.isCurrent(
        requestId
      )
    ) {
      loadingContext.value = false
    }
  }
}

async function loadQuestions() {
  const {
    requestId,
    signal,
  } = questionsRequest.begin()

  questions.value = []

  const topicId = Number(
    selectedTopicId.value || 0
  )

  if (!topicId) {
    loadingQuestions.value = false
    return
  }

  loadingQuestions.value = true

  try {
    const response =
      await questionsApi.getAll(
        {
          topicId,
        },
        { signal }
      )

    if (
      !questionsRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    questions.value =
      listFromResponse(response)
        .sort(
          (left, right) =>
            Number(left.ordinal ?? 0) -
            Number(right.ordinal ?? 0)
        )
  } catch (error) {
    if (
      !questionsRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    notice.value = {
      type: 'danger',
      message: getApiErrorMessage(
        error,
        'Не удалось загрузить вопросы темы'
      ),
    }
  } finally {
    if (
      questionsRequest.isCurrent(
        requestId
      )
    ) {
      loadingQuestions.value = false
    }
  }
}

const {
  saving,
  createAssessment,
} = useAssessmentEditorSaveFlow({
  form,
  selectedTopicId,
  selectedTeamIds,
  teamTargets,
  assignmentTarget,
  selectedCourseVersionId,
  courseVersionLabel: (versionId) => courseVersionById(versionId)?.label ?? '',
  validationError,
  ensureSelectedMembershipActive,
  markEditorClean,
  notice,
})

watch(
  selectedMembershipId,
  () => {
    if (initialized.value) {
      loadSkillContext()
    }
  }
)

watch(
  selectedTopicId,
  () => {
    if (initialized.value) {
      loadQuestions()
    }
  }
)

onBeforeUnmount(() => {
  contextRequest.invalidate()
  questionsRequest.invalidate()
})

onMounted(async () => {
  setDefaultDates()
  markEditorClean()

  try {
    await loadMentorSkills({
      preferredSkillId:
        route.query.skillId,
      preferredMembershipId:
        route.query
          .skillMembershipId,
    })

    initialized.value = true

    if (selectedSkillId.value) {
      await loadSkillContext()
    }

    if (!membershipOptions.value.length) {
      notice.value = {
        type: 'info',
        message:
          'Нет навыков наставника для создания ассессментов.',
      }
    }
  } catch (error) {
    notice.value = {
      type: 'danger',
      message: getApiErrorMessage(
        error,
        error.message
      ),
    }
  } finally {
    markInitialContextClean()
  }
})
</script>

<template>
  <MentorPageShell
    title="Создание ассессмента"
    subtitle="Ассессмент создаётся на уровне навыка, собирается из вопросов выбранной темы и назначается активным учебным командам наставника."
  >
    <UiAlert
      v-if="notice.message"
      :variant="notice.type"
      :message="notice.message"
      closable
      @close="notice.message = ''"
    />

    <div class="mentor-layout">
      <div class="mentor-stack">
        <UiCard
          title="Шаг 1 · Контекст"
          description="Выберите навык, команды и тему."
        >
          <div class="mentor-stack">
            <UiSelect
              v-model="selectedMembershipId"
              label="Навык"
              :options="membershipOptions"
              placeholder="Выберите навык"
              :disabled="loadingSkills || !membershipOptions.length"
            />

            <fieldset class="mentor-assign-target">
              <legend class="mentor-field-label">
                Кому назначить ассессмент
              </legend>

              <UiRadio
                v-model="assignmentTarget"
                name="assessment-assign-target"
                value="teams"
                label="Командам"
                description="Назначение на нагрузку наставников выбранных команд."
              />

              <UiRadio
                v-model="assignmentTarget"
                name="assessment-assign-target"
                value="version"
                label="Версии курса"
                description="Ассессмент получат все команды, которым администратор выдал версию в нагрузке наставников, в том числе выданные позже."
              />
            </fieldset>

            <UiSelect
              v-if="assignmentTarget === 'version'"
              v-model="selectedCourseVersionId"
              label="Версия курса"
              :options="courseVersionOptions"
              :placeholder="loadingCourseVersions ? 'Загрузка версий...' : (courseVersionOptions.length ? 'Выберите версию' : 'У навыка нет версий курса')"
              :disabled="!courseVersionOptions.length"
            />

            <div v-else>
              <span class="mentor-field-label">
                Команды, которым назначается ассессмент
              </span>

              <UiEmptyState
                v-if="!selectedSkillId"
                description="Сначала выберите навык."
                compact
              />

              <UiLoadingState
                v-else-if="loadingContext"
                compact
                label="Загрузка команд..."
              />

              <UiEmptyState
                v-else-if="!teamTargets.length"
                description="Для этого навыка пока нет активных назначений на учебные команды."
                compact
              />

              <div
                v-else
                class="mentor-selection-grid"
              >
                <UiCheckbox
                  mode="multiple"
                  v-for="target in teamTargets"
                  :key="target.teamId"
                  v-model="selectedTeamIds"
                  :value="target.teamId"
                  :label="target.teamName"
                  :description="`Назначений: ${target.assignmentIds.length}`"
                />
              </div>
            </div>

            <div class="mentor-grid">
              <UiSelect
                v-model="selectedTopicId"
                label="Тема"
                :options="topicOptions"
                placeholder="Выберите тему"
                :disabled="!topicOptions.length"
              />

              <div class="mentor-inline-actions mentor-inline-actions--mobile-stack">
                <UiButton
                  :to="{
                    name: 'mentor-topics',
                    query: routeQuery(),
                  }"
                >
                  Темы навыка
                </UiButton>

                <UiButton
                  v-if="selectedTopicId"
                  :to="{
                    name: 'mentor-questions',
                    query: routeQuery(),
                  }"
                >
                  Вопросы темы
                </UiButton>
              </div>
            </div>
          </div>
        </UiCard>

        <UiCard title="Шаг 2 · Параметры ассессмента">
          <div class="mentor-stack">
            <UiInput
              v-model="form.title"
              label="Название ассессмента"
              maxlength="200"
              required
            />

            <UiTextarea
              v-model="form.description"
              label="Описание"
              maxlength="4000"
            />
          </div>
        </UiCard>

        <UiCard
          title="Шаг 3 · Правила отбора вопросов"
          :description="ruleSummary"
        >
          <div class="mentor-grid--3 mentor-grid">
            <UiInput
              v-model="form.questionCount"
              label="Всего вопросов"
              type="number"
              min="1"
              step="1"
              required
            />

            <UiInput
              v-model="form.attemptsAllowed"
              label="Попыток"
              type="number"
              min="1"
              step="1"
              required
            />

            <UiInput
              v-model="form.textQuestionCount"
              label="Текстовых"
              type="number"
              min="0"
              step="1"
            />

            <UiInput
              v-model="form.singleAnswerQuestionCount"
              label="С одним ответом"
              type="number"
              min="0"
              step="1"
            />

            <UiInput
              v-model="form.multipleAnswerQuestionCount"
              label="С несколькими ответами"
              type="number"
              min="0"
              step="1"
            />

            <UiInput
              v-model="form.matchingQuestionCount"
              label="На соответствие"
              type="number"
              min="0"
              step="1"
            />
          </div>

          <UiCheckbox
            v-model="form.showAiFeedback"
            class="mentor-assessment-ai-feedback"
            label="Показывать сотрудникам комментарий ИИ к свободным ответам"
          />
        </UiCard>

        <UiCard title="Шаг 4 · Публикация и доступ">
          <div class="mentor-stack">
            <div class="mentor-grid--3 mentor-grid">
              <UiSelect
                v-model="form.status"
                label="Статус назначения"
                :options="statusOptions"
              />

              <UiInput
                v-model="form.availableFrom"
                label="Доступен с"
                type="datetime-local"
                required
              />

              <UiInput
                v-model="form.availableUntil"
                label="Доступен до"
                type="datetime-local"
                required
              />
            </div>

            <UiAlert
              :variant="validationError ? 'info' : 'success'"
              :message="
                validationError
                  ? validationError
                  : 'Все обязательные параметры заполнены. Ассессмент готов к созданию.'
              "
            />

            <UiButton
              variant="primary"
              size="lg"
              :loading="saving"
              loading-text="Создание ассессмента..."
              @click="createAssessment"
            >
              Создать ассессмент
            </UiButton>
          </div>
        </UiCard>
      </div>

      <UiCard
        title="Вопросы выбранной темы"
        :description="`Всего: ${questions.length}. Активных: ${activeQuestions.length}.`"
      >
        <UiLoadingState
          v-if="loadingQuestions"
          compact
          label="Загрузка вопросов..."
        />

        <UiEmptyState
          v-else-if="!selectedTopicId"
          description="Выберите тему, чтобы проверить доступный банк вопросов."
          compact
        />

        <UiEmptyState
          v-else-if="!questions.length"
          description="Список вопросов пуст."
          compact
        />

        <template v-else>
          <UiButton
            variant="secondary"
            size="sm"
            :label="questionPreviewOpen ? 'Скрыть вопросы' : 'Показать вопросы'"
            @click="questionPreviewOpen = !questionPreviewOpen"
          />

          <div
            v-if="questionPreviewOpen"
            class="mentor-entity-list"
          >
            <article
              v-for="question in questions"
              :key="question.id"
              class="mentor-entity-card"
            >
            <div class="mentor-entity-card__header">
              <div class="mentor-entity-card__heading">
                <span class="mentor-entity-card__eyebrow">
                  {{ question.ordinal }} · {{ questionTypeLabel(question.type) }}
                </span>
                <h3 class="mentor-entity-card__title">
                  {{ question.question }}
                </h3>
              </div>

              <span
                class="mentor-status"
                :class="{
                  'mentor-status--success': question.active,
                }"
              >
                {{ question.active ? 'Активен' : 'Скрыт' }}
              </span>
            </div>

            <div class="mentor-entity-card__meta">
              <span>Баллы: {{ question.points }}</span>
            </div>
            </article>
          </div>
        </template>
      </UiCard>
    </div>
  </MentorPageShell>

  <UiUnsavedChangesConfirm
    v-model="navigationConfirmVisible"
    title="Есть несохранённый ассессмент"
    message="Если покинуть страницу сейчас, несохранённые параметры ассессмента будут потеряны."
    continue-label="Продолжить редактирование"
    discard-label="Покинуть без сохранения"
    :busy="saving"
    @continue="continueNavigationEditing"
    @discard="discardAndNavigate"
  />
</template>
