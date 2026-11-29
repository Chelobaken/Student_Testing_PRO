<script setup>
import {
  computed,
  onMounted,
  ref,
  watch,
} from 'vue'

import {
  useRoute,
} from 'vue-router'

import {
  getApiErrorMessage,
} from '@/api'

import {
  UiAlert,
  UiButton,
  UiCard,
  UiCheckbox,
  UiDialog,
  UiDrawer,
  UiEmptyState,
  UiLoadingState,
  UiFileInput,
  UiFilterBar,
  UiInput,
  UiSelect,
  UiTextarea,
  UiUnsavedChangesConfirm,
} from '@/components/ui'

import GradingCriteriaField from '@/components/questions/GradingCriteriaField.vue'
import MatchingPairsEditor from '@/components/questions/MatchingPairsEditor.vue'
import MentorPageShell from '@/components/mentor/MentorPageShell.vue'

import {
  useQuestionEditorState,
} from '@/composables/questions/useQuestionEditorState'

import {
  useQuestionImport,
} from '@/composables/questions/useQuestionImport'

import {
  useQuestionMutations,
} from '@/composables/questions/useQuestionMutations'

import {
  useQuestionDrawerWorkspace,
} from '@/composables/questions/useQuestionDrawerWorkspace'

import {
  useQuestionFilters,
} from '@/composables/questions/useQuestionFilters'

import {
  useQuestionOptions,
} from '@/composables/questions/useQuestionOptions'

import {
  useQuestionTopicContext,
} from '@/composables/questions/useQuestionTopicContext'

import {
  useQuestionsList,
} from '@/composables/questions/useQuestionsList'

import {
  useMentorSkills,
} from '@/composables/mentor/useMentorSkills'

import {
  normalizeMatchingPairs,
} from '@/utils/matchingPairs'

import {
  apiFieldError,
} from '@/utils/apiErrorPresentation'

import {
  clearFormFieldError,
  focusFirstInvalidField,
} from '@/utils/formErrorLifecycle'

const route = useRoute()

const {
  loadingSkills,
  selectedMembershipId,
  selectedSkillId,
  selectedMembership,
  selectedSkill,
  membershipOptions,
  ensureSelectedMembershipActive,
  loadMentorSkills,
} = useMentorSkills()

const initialized = ref(false)
const formError = ref('')
const formFieldErrors = ref({})
const questionFormElement = ref(null)

const notice = ref({
  type: 'info',
  message: '',
})

const {
  selectedTopicId,
  selectedImportTopicId,
  topicOptions,
  currentTopic,
  loadTopics: loadTopicContext,
} = useQuestionTopicContext({
  route,
  selectedMembership,
  notice,
})

const {
  questions,
  loading,
  loadQuestions,
  resetQuestions,
} = useQuestionsList({
  selectedTopicId,
  notice,
})

const {
  importing,
  importDialogVisible,
  importError,
  wordFiles,
  fileInputKey,
  openImportDialog,
  closeImportDialog,
  onWordFiles,
  importWord,
} = useQuestionImport({
  selectedMembership,
  topicOptions,
  selectedTopicId,
  selectedImportTopicId,
  ensureSelectedMembershipActive,
  loadQuestions,
  notice,
})

const questionTypeOptions = [
  {
    value: 1,
    label: 'Один вариант ответа',
  },
  {
    value: 2,
    label: 'Несколько вариантов ответа',
  },
  {
    value: 3,
    label: 'Соответствие колонок',
  },
  {
    value: 4,
    label: 'Текстовый ответ',
  },
]

const questionTypeFilterOptions = [
  { value: 'all', label: 'Все типы' },
  ...questionTypeOptions,
]

const statusOptions = [
  { value: 'all', label: 'Все статусы' },
  { value: 'active', label: 'Активные' },
  { value: 'hidden', label: 'Скрытые' },
]

const sortOptions = [
  { value: 'ordinal', label: 'По порядку' },
  { value: 'points-desc', label: 'Сначала больше баллов' },
  { value: 'type', label: 'По типу вопроса' },
  { value: 'text', label: 'По тексту А–Я' },
]

const {
  form,
  isOpen: questionDrawerOpen,
  isCreate,
  dirty: questionDirty,
  saving: savingQuestion,
  confirmCloseVisible,
  openCreate,
  openEdit,
  closeImmediately,
  discardAndClose,
  continueEditing,
  beginSaving,
  finishSaving,
  failSaving,
  isSelectableType,
  isMatchingType,
  isTextType,
  drawerTitle,
  validation: questionValidation,
  validationMessage: questionValidationMessage,
} = useQuestionEditorState({
  selectedMembership,
  selectedTopicId,
})

const {
  options,
  loadingOptions,
  savingOption,
  optionForm,
  optionDraftDirty,
  resetOptionForm,
  editOption,
  clearOptions,
  loadOptions,
  saveOption,
} = useQuestionOptions({
  form,
  isSelectableType,
  ensureSelectedMembershipActive,
  notice,
  formError,
})

const canCreateQuestion = computed(() => {
  return Boolean(
    selectedMembership.value &&
    selectedTopicId.value
  )
})

const contextHint = computed(() => {
  if (!selectedMembership.value) {
    return 'Выберите навык наставника, затем тему для работы с банком вопросов.'
  }

  if (!selectedTopicId.value) {
    return selectedSkill.value
      ? `Навык «${selectedSkill.value.name}». Выберите тему.`
      : 'Выберите тему.'
  }

  return currentTopic.value
    ? `Навык «${selectedSkill.value?.name ?? ''}», тема «${currentTopic.value.name}».`
    : 'Открыта выбранная тема навыка.'
})

function questionTypeLabel(type) {
  switch (Number(type)) {
    case 1:
      return 'Один вариант'
    case 2:
      return 'Несколько вариантов'
    case 3:
      return 'Соответствие'
    case 4:
      return 'Текстовый ответ'
    default:
      return `Тип ${type}`
  }
}

function questionMatchingPairs(question) {
  return normalizeMatchingPairs(
    question?.matchingPairs
  )
}

function questionDisplayAnswer(question) {
  if (Number(question.type) === 3) {
    return ''
  }

  return question.correctAnswer || ''
}

const {
  searchQuery,
  typeFilter,
  statusFilter,
  sortMode,
  questionStats,
  hasActiveFilters,
  filteredQuestions,
  filterResultText,
  resetFilters,
} = useQuestionFilters({
  questions,
  selectedTopicId,
  questionTypeLabel,
  questionDisplayAnswer,
})

function routeQuery(topicId = null) {
  const query = {}

  if (selectedSkillId.value) {
    query.skillId = selectedSkillId.value
  }

  if (selectedMembership.value) {
    query.skillMembershipId = selectedMembership.value.id
  }

  if (topicId || selectedTopicId.value) {
    query.topicId = topicId || selectedTopicId.value
  }

  return query
}

const {
  openCreateQuestion,
  editQuestion,
  requestQuestionDrawerClose,
  handleQuestionDrawerVisibility,
  discardQuestionDrawer,
  closeQuestionDrawerImmediately,
  handleQuestionTypeChange,
} = useQuestionDrawerWorkspace({
  canCreateQuestion,
  questions,
  form,
  formError,
  savingQuestion,
  savingOption,
  questionDirty,
  optionDraftDirty,
  confirmCloseVisible,
  openCreate,
  openEdit,
  closeImmediately,
  discardAndClose,
  resetOptionForm,
  clearOptions,
  loadOptions,
  notice,
})

async function loadTopics() {
  resetQuestions()
  clearOptions()
  closeQuestionDrawerImmediately()

  await loadTopicContext()
}

async function focusQuestionFormErrors() {
  await focusFirstInvalidField(
    questionFormElement.value
  )
}

const {
  togglingQuestionId,
  saveQuestion,
  toggleQuestionActive,
} = useQuestionMutations({
  form,
  formError,
  selectedTopicId,
  questions,
  notice,
  questionValidation,
  questionValidationMessage,
  formFieldErrors,
  focusFormErrors:
    focusQuestionFormErrors,
  beginSaving,
  saving: savingQuestion,
  finishSaving,
  failSaving,
  ensureSelectedMembershipActive,
  loadQuestions,
  openEdit,
  loadOptions,
  clearOptions,
})

watch(
  selectedMembershipId,
  () => {
    if (!initialized.value) {
      return
    }

    closeQuestionDrawerImmediately()
    closeImportDialog()
    resetFilters()
    loadTopics()
  }
)

watch(
  selectedTopicId,
  async (value) => {
    selectedImportTopicId.value = value

    if (!initialized.value) {
      return
    }

    closeQuestionDrawerImmediately()
    resetFilters()
    await loadQuestions()
  }
)

onMounted(async () => {
  try {
    await loadMentorSkills({
      preferredSkillId: route.query.skillId,
      preferredMembershipId:
        route.query.skillMembershipId,
    })

    initialized.value = true

    if (selectedSkillId.value) {
      await loadTopics()
    }

    if (!membershipOptions.value.length) {
      notice.value = {
        type: 'info',
        message:
          'Нет навыков наставника для работы с вопросами.',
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
  }
})
</script>

<template>
  <MentorPageShell
    title="Вопросы навыка"
    subtitle="Создавайте, импортируйте и редактируйте вопросы выбранной темы."
  >
    <UiAlert
      v-if="notice.message"
      :variant="notice.type"
      :message="notice.message"
      closable
      @close="notice.message = ''"
    />

    <UiCard
      title="Контекст вопросов"
      :description="contextHint"
    >
      <div class="mentor-question-context">
        <div class="mentor-grid">
          <UiSelect
            v-model="selectedMembershipId"
            label="Навык наставника"
            :options="membershipOptions"
            placeholder="Выберите навык"
            :disabled="loadingSkills || !membershipOptions.length"
          />

          <UiSelect
            v-model="selectedTopicId"
            label="Тема"
            :options="topicOptions"
            placeholder="Выберите тему"
            :disabled="!topicOptions.length"
          />
        </div>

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
              name: 'mentor-assessment-create',
              query: routeQuery(),
            }"
          >
            Создать ассессмент по теме
          </UiButton>
        </div>
      </div>
    </UiCard>

    <UiCard
      title="Банк вопросов"
      :description="questionStats"
    >
      <div class="mentor-stack">
        <UiFilterBar
          v-model="searchQuery"
          search-placeholder="Текст, ответ или номер вопроса"
          :result-text="filterResultText"
          :reset-disabled="!hasActiveFilters"
          @reset="resetFilters"
        >
          <template #filters>
            <UiSelect
              v-model="typeFilter"
              label="Тип"
              :options="questionTypeFilterOptions"
              size="sm"
            />

            <UiSelect
              v-model="statusFilter"
              label="Статус"
              :options="statusOptions"
              size="sm"
            />

            <UiSelect
              v-model="sortMode"
              label="Сортировка"
              :options="sortOptions"
              size="sm"
            />
          </template>

          <template #actions>
            <UiButton
              size="sm"
              icon="pi pi-file-import"
              label="Импорт Word"
              :disabled="!topicOptions.length"
              @click="openImportDialog"
            />

            <UiButton
              variant="primary"
              size="sm"
              icon="pi pi-plus"
              label="Добавить вопрос"
              :disabled="!canCreateQuestion"
              @click="openCreateQuestion"
            />
          </template>
        </UiFilterBar>

        <UiLoadingState
          v-if="loading"
          compact
          label="Загрузка вопросов..."
        />

        <UiEmptyState
          v-else-if="!selectedMembership"
          description="Выберите навык наставника."
          compact
        />

        <UiEmptyState
          v-else-if="!selectedTopicId"
          description="Выберите тему, чтобы открыть банк вопросов."
          compact
        />

        <UiEmptyState
          v-else-if="!questions.length"
          description="В выбранной теме пока нет вопросов. Добавьте первый вопрос кнопкой выше или импортируйте .docx."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredQuestions.length"
          description="По текущему поиску и фильтрам вопросы не найдены."
          compact
        >
          <template #actions>
            <UiButton
              variant="secondary"
              size="sm"
              label="Сбросить фильтры"
              @click="resetFilters"
            />
          </template>
        </UiEmptyState>

        <div
          v-else
          class="mentor-entity-list"
        >
          <article
            v-for="question in filteredQuestions"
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

            <div
              v-if="Number(question.type) === 3 && questionMatchingPairs(question).length"
              class="mentor-matching-preview"
            >
              <div
                v-for="pair in questionMatchingPairs(question)"
                :key="`${question.id}-${pair.ordinal}`"
                class="mentor-matching-preview__pair"
              >
                <span class="mentor-matching-preview__number">{{ pair.ordinal }}</span>
                <span>{{ pair.left }}</span>
                <i class="pi pi-arrow-right" aria-hidden="true" />
                <strong>{{ pair.right }}</strong>
              </div>
            </div>

            <p
              v-else-if="questionDisplayAnswer(question)"
              class="mentor-entity-card__description mentor-question-answer-preview"
            >
              {{ questionDisplayAnswer(question) }}
            </p>

            <div class="mentor-entity-card__meta">
              <span>Баллы: {{ question.points }}</span>
            </div>

            <div class="mentor-entity-card__actions">
              <UiButton
                size="sm"
                icon="pi pi-pencil"
                label="Изменить"
                @click="editQuestion(question)"
              />

              <UiButton
                size="sm"
                :loading="Number(togglingQuestionId) === Number(question.id)"
                :loading-text="question.active ? 'Скрытие...' : 'Активация...'"
                @click="toggleQuestionActive(question)"
              >
                {{ question.active ? 'Скрыть' : 'Активировать' }}
              </UiButton>
            </div>
          </article>
        </div>
      </div>
    </UiCard>

    <UiDrawer
      :model-value="questionDrawerOpen"
      :title="drawerTitle"
      width="46rem"
      @update:model-value="handleQuestionDrawerVisibility"
    >
      <div
        ref="questionFormElement"
        class="mentor-stack mentor-question-drawer"
      >
        <UiAlert
          v-if="formError"
          variant="danger"
          :message="formError"
          closable
          @close="formError = ''"
        />

        <section class="mentor-question-form-section">
          <div class="mentor-question-form-section__heading">
            <span class="mentor-muted">Вопрос</span>
            <strong>
              {{ isCreate ? 'Новая запись банка' : `ID ${form.id}` }}
            </strong>
          </div>

          <UiTextarea
            v-model="form.question"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'question')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'question')"
            label="Текст вопроса"
            maxlength="2000"
            required
          />

          <div class="mentor-grid--3 mentor-grid">
            <UiSelect
              v-model="form.type"
              :error="apiFieldError({ fieldErrors: formFieldErrors }, 'type')"
              label="Тип"
              :options="questionTypeOptions"
              @update:model-value="(value) => {
                clearFormFieldError(formFieldErrors, formError, 'type')
                handleQuestionTypeChange(value)
              }"
            />

            <UiInput
              v-model="form.points"
            @update:model-value="clearFormFieldError(formFieldErrors, formError, 'points')"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'points')"
              label="Баллы"
              type="number"
              min="0"
              step="0.01"
            />

            <UiInput
              v-model="form.ordinal"
            @update:model-value="clearFormFieldError(formFieldErrors, formError, 'ordinal')"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'ordinal')"
              label="Порядок"
              type="number"
              min="1"
              step="1"
            />
          </div>

          <UiInput
            v-if="isTextType"
            v-model="form.correctAnswer"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'correctAnswer')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'correctAnswer')"
            label="Правильный ответ"
            hint="Можно указать несколько допустимых вариантов через символ | или с новой строки."
            maxlength="2000"
          />

          <GradingCriteriaField
            v-if="isTextType"
            v-model="form.gradingCriteria"
            :question="form.question"
            :correct-answer="form.correctAnswer"
            :points="form.points"
            :disabled="savingQuestion"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'gradingCriteria')"
            @update:model-value="clearFormFieldError(formFieldErrors, formError, 'gradingCriteria')"
          />

          <MatchingPairsEditor
            v-if="isMatchingType"
            v-model="form.matchingPairs"
            :disabled="savingQuestion"
            @update:model-value="clearFormFieldError(formFieldErrors, formError, 'matchingPairs')"
          />

          <UiCheckbox
            v-if="!isCreate"
            v-model="form.active"
            label="Вопрос активен"
          />
        </section>

        <section
          v-if="isSelectableType"
          class="mentor-question-form-section"
        >
          <div class="mentor-question-form-section__heading">
            <span class="mentor-muted">Варианты ответа</span>
            <strong>
              {{ form.id ? `${options.length} вариантов` : 'После сохранения вопроса' }}
            </strong>
          </div>

          <UiEmptyState
            v-if="!form.id"
            description="Сначала сохраните вопрос. После получения ID управление вариантами станет доступно в этой же панели."
            compact
          />

          <template v-else>
            <UiLoadingState
              v-if="loadingOptions"
              compact
              label="Загрузка вариантов..."
            />

            <UiEmptyState
              v-else-if="!options.length"
              description="У вопроса пока нет вариантов ответа. Добавьте первый вариант ниже."
              compact
            />

            <div
              v-else
              class="mentor-choice-list"
            >
              <div
                v-for="option in options"
                :key="option.id"
                class="mentor-choice-row"
              >
                <div class="mentor-choice-row__copy">
                  <strong class="mentor-choice-row__title">
                    {{ option.ordinal }}. {{ option.text }}
                  </strong>
                  <span class="mentor-choice-row__meta">
                    {{ option.correct ? 'Правильный вариант' : 'Обычный вариант' }}
                  </span>
                </div>

                <UiButton
                  size="sm"
                  icon="pi pi-pencil"
                  label="Изменить"
                  @click="editOption(option)"
                />
              </div>
            </div>

            <div class="mentor-divider" />

            <UiInput
              v-model="optionForm.text"
              label="Текст варианта"
              maxlength="2000"
            />

            <div class="mentor-grid">
              <UiInput
                v-model="optionForm.ordinal"
                label="Порядок"
                type="number"
                min="1"
                step="1"
              />

              <UiCheckbox
                v-model="optionForm.correct"
                label="Правильный вариант"
              />
            </div>

            <div class="mentor-actions mentor-actions--mobile-stack">
              <UiButton
                variant="primary"
                :loading="savingOption"
                loading-text="Сохранение..."
                @click="saveOption"
              >
                {{ optionForm.id ? 'Сохранить вариант' : 'Добавить вариант' }}
              </UiButton>

              <UiButton
                :disabled="savingOption"
                @click="resetOptionForm"
              >
                Очистить вариант
              </UiButton>
            </div>
          </template>
        </section>
      </div>

      <template #footer>
        <div class="mentor-question-drawer__footer">
          <UiButton
            variant="secondary"
            label="Закрыть"
            :disabled="savingQuestion || savingOption"
            @click="requestQuestionDrawerClose"
          />

          <UiButton
            variant="primary"
            :loading="savingQuestion"
            loading-text="Сохранение..."
            :label="form.id ? 'Сохранить вопрос' : 'Создать вопрос'"
            :disabled="savingOption"
            @click="saveQuestion"
          />
        </div>
      </template>
    </UiDrawer>

    <UiUnsavedChangesConfirm
      v-model="confirmCloseVisible"
      :busy="savingQuestion || savingOption"
      @continue="continueEditing"
      @discard="discardQuestionDrawer"
    />

    <UiDialog
      v-model="importDialogVisible"
      title="Импорт вопросов из Word"
      width="34rem"
      :close-on-escape="!importing"
      :closable="!importing"
    >
      <div class="mentor-stack">
        <p class="mentor-muted mentor-question-dialog-copy">
          Выберите тему и .docx. Импорт не меняет текущие фильтры банка вопросов.
        </p>

        <UiAlert
          v-if="importError"
          variant="danger"
          :message="importError"
        />

        <UiSelect
          v-model="selectedImportTopicId"
          label="Тема для импорта"
          :options="topicOptions"
          placeholder="Выберите тему"
          :disabled="importing || !topicOptions.length"
        />

        <UiFileInput
          :key="fileInputKey"
          label="Файл .docx"
          accept=".docx,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
          :disabled="importing || !selectedImportTopicId"
          @files-change="onWordFiles"
        />
      </div>

      <template #footer>
        <div class="mentor-actions mentor-actions--mobile-stack">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="importing"
            @click="closeImportDialog"
          />

          <UiButton
            variant="primary"
            :loading="importing"
            loading-text="Импорт..."
            label="Импортировать"
            :disabled="!selectedImportTopicId || !wordFiles.length"
            @click="importWord"
          />
        </div>
      </template>
    </UiDialog>
  </MentorPageShell>
</template>

<style scoped>
.mentor-question-context {
  min-width: 0;
  display: grid;
  gap: 14px;
}

.mentor-question-answer-preview {
  padding: 10px 12px;
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 9px;
  white-space: pre-wrap;
}

.mentor-matching-preview {
  min-width: 0;
  display: grid;
  gap: 6px;
}

.mentor-matching-preview__pair {
  min-width: 0;
  padding: 8px 10px;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto minmax(0, 1fr);
  align-items: center;
  gap: 8px;
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 8px;
}

.mentor-matching-preview__pair > span,
.mentor-matching-preview__pair > strong {
  min-width: 0;
  overflow-wrap: anywhere;
}

.mentor-matching-preview__pair > i {
  color: var(--st-text-secondary);
}

.mentor-matching-preview__number {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  color: var(--st-primary-soft-text);
  background: var(--st-primary-soft);
  border-radius: 7px;
  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-question-drawer {
  min-width: 0;
  padding-bottom: 4px;
}

.mentor-question-form-section {
  min-width: 0;
  padding: 14px;
  display: grid;
  gap: 14px;
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 12px;
}

.mentor-question-form-section__heading {
  min-width: 0;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.mentor-question-form-section__heading strong {
  min-width: 0;
  color: var(--st-text);
  overflow-wrap: anywhere;
}

.mentor-question-drawer__footer {
  width: 100%;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.mentor-question-dialog-copy {
  margin: 0;
  line-height: 1.55;
}

@media (max-width: 640px) {
  .mentor-matching-preview__pair {
    grid-template-columns: auto minmax(0, 1fr);
  }

  .mentor-matching-preview__pair > i {
    grid-column: 2;
    transform: rotate(90deg);
  }

  .mentor-matching-preview__pair > strong {
    grid-column: 2;
  }

  .mentor-question-form-section {
    padding: 12px;
  }

  .mentor-question-drawer__footer,
  .mentor-question-drawer__footer > * {
    width: 100%;
  }

  .mentor-question-drawer__footer {
    flex-direction: column-reverse;
  }
}
</style>
