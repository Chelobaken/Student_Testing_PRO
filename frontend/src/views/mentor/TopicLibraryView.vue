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
} from '@/api'

import {
  apiFieldError,
} from '@/utils/apiErrorPresentation'

import {
  clearFormFieldError,
  focusFirstInvalidField,
} from '@/utils/formErrorLifecycle'

import {
  UiActionMenu,
  UiAlert,
  UiButton,
  UiCard,
  UiDialog,
  UiEmptyState,
  UiLoadingState,
  UiFilterBar,
  UiInput,
  UiSelect,
  UiTextarea,
  UiUnsavedChangesConfirm,
  useOverlayForm,
} from '@/components/ui'

import MentorPageShell from '@/components/mentor/MentorPageShell.vue'

import {
  useMentorSkills,
} from '@/composables/mentor/useMentorSkills'

import {
  useMentorTopicsData,
} from '@/composables/mentor/useMentorTopicsData'

import {
  useMentorTopicMutations,
} from '@/composables/mentor/useMentorTopicMutations'

const route = useRoute()

const {
  loadingSkills,
  selectedMembershipId,
  selectedMembership,
  selectedSkillId,
  selectedSkill,
  membershipOptions,
  ensureSelectedMembershipActive,
  loadMentorSkills,
} = useMentorSkills()

const initialized = ref(false)
const topicFormElement = ref(null)

const {
  form,
  model: topicDialogModel,
  isOpen: topicDialogOpen,
  isCreate,
  saving,
  confirmCloseVisible,
  openCreate,
  openEdit,
  requestClose,
  closeImmediately,
  discardAndClose,
  continueEditing,
  beginSaving,
  finishSaving,
  failSaving,
} = useOverlayForm({
  createDefault: () => ({
    id: null,
    ordinal: 1,
    name: '',
    description: '',
  }),
  mapEntity: (topic) => ({
    id: topic.id,
    ordinal: Number(topic.ordinal ?? 1),
    name: topic.name ?? '',
    description: topic.description ?? '',
  }),
})

function openEditTopic(topic) {
  formError.value = ''
  openEdit(topic)
}

const {
  descriptionOptions,
  sortOptions,
  topics,
  loading,
  notice,
  searchQuery,
  descriptionFilter,
  sortMode,
  canEdit,
  contextHint,
  hasActiveFilters,
  filteredTopics,
  filterResultText,
  routeQuery,
  nextOrdinal,
  resetFilters,
  loadTopics,
  dispose: disposeTopicsData,
} = useMentorTopicsData({
  route,
  selectedMembership,
  selectedSkillId,
  selectedSkill,
  onOpenRouteTopic: openEditTopic,
})

function topicActionItems(topic) {
  return [
    {
      label: 'Изменить',
      icon: 'pi pi-pencil',
      command: () => openEditTopic(topic),
    },
    {
      label: 'Удалить',
      icon: 'pi pi-trash',
      danger: true,
      command: () => requestDeleteTopic(topic),
    },
  ]
}

function openCreateTopic() {
  if (!canEdit.value) {
    notice.value = {
      type: 'danger',
      message: 'Выберите навык наставника.',
    }
    return
  }

  formError.value = ''
  formFieldErrors.value = {}
  openCreate({
    ordinal: nextOrdinal(),
  })
}

const topicDialogTitle = computed(() =>
  isCreate.value
    ? 'Создание темы'
    : 'Редактирование темы'
)

async function focusTopicFormErrors() {
  await focusFirstInvalidField(
    topicFormElement.value
  )
}

const {
  deleteTarget,
  deleteConfirmVisible,
  deletingId,
  deleteError,
  formError,
  formFieldErrors,
  requestDeleteTopic,
  closeDeleteDialog,
  saveTopic,
  deleteTopic,
} = useMentorTopicMutations({
  form,
  selectedMembership,
  topics,
  notice,
  ensureSelectedMembershipActive,
  beginSaving,
  saving,
  finishSaving,
  failSaving,
  loadTopics,
  focusFormErrors:
    focusTopicFormErrors,
})

watch(
  selectedMembershipId,
  () => {
    if (!initialized.value) {
      return
    }

    if (topicDialogOpen.value) {
      closeImmediately()
    }

    closeDeleteDialog()
    resetFilters()
    loadTopics({ openRouteTopic: true })
  }
)

onBeforeUnmount(disposeTopicsData)

onMounted(async () => {
  try {
    await loadMentorSkills({
      preferredSkillId: route.query.skillId,
      preferredMembershipId: route.query.skillMembershipId,
    })

    initialized.value = true

    if (selectedMembershipId.value) {
      await loadTopics({ openRouteTopic: true })
    }

    if (!membershipOptions.value.length) {
      notice.value = {
        type: 'info',
        message:
          'Нет активных назначений наставника на навыки для управления темами.',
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
    title="Темы навыка"
    subtitle="Создавайте, редактируйте и находите темы выбранного навыка."
  >
    <UiAlert
      v-if="notice.message"
      :variant="notice.type"
      :message="notice.message"
      closable
      @close="notice.message = ''"
    />

    <UiCard
      title="Контекст навыка"
      :description="contextHint"
    >
      <div class="mentor-topic-context">
        <UiSelect
          v-model="selectedMembershipId"
          label="Навык наставника"
          :options="membershipOptions"
          placeholder="Выберите навык"
          :disabled="loadingSkills || !membershipOptions.length"
        />

        <div
          v-if="selectedMembership"
          class="mentor-inline-actions mentor-inline-actions--mobile-stack mentor-topic-context__actions"
        >
          <UiButton
            :to="{
              name: 'mentor-questions',
              query: routeQuery(),
            }"
          >
            Банк вопросов
          </UiButton>

          <UiButton
            :to="{
              name: 'mentor-assessment-create',
              query: routeQuery(),
            }"
          >
            Создать ассессмент
          </UiButton>
        </div>
      </div>
    </UiCard>

    <UiCard
      title="Темы"
      :description="
        selectedSkill && selectedMembership
          ? `Рабочее пространство навыка «${selectedSkill.name}».`
          : 'Выберите навык наставника, чтобы открыть список тем.'
      "
    >
      <div class="mentor-stack">
        <UiFilterBar
          v-model="searchQuery"
          search-placeholder="Название, описание или номер темы"
          :result-text="filterResultText"
          :reset-disabled="!hasActiveFilters"
          @reset="resetFilters"
        >
          <template #filters>
            <UiSelect
              v-model="descriptionFilter"
              label="Описание"
              :options="descriptionOptions"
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
              variant="primary"
              size="sm"
              icon="pi pi-plus"
              label="Добавить тему"
              :disabled="!canEdit"
              @click="openCreateTopic"
            />
          </template>
        </UiFilterBar>

        <UiLoadingState
          v-if="loading"
          compact
          label="Загрузка тем..."
        />

        <UiEmptyState
          v-else-if="!selectedMembership"
          description="Выберите навык наставника, чтобы увидеть его темы."
          compact
        />

        <UiEmptyState
          v-else-if="!topics.length"
          description="Для выбранного назначения наставника пока нет тем. Добавьте первую тему кнопкой выше."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredTopics.length"
          description="По текущему поиску и фильтрам темы не найдены."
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
            v-for="topic in filteredTopics"
            :key="topic.id"
            class="mentor-entity-card"
          >
            <div class="mentor-entity-card__header">
              <div class="mentor-entity-card__heading">
                <span class="mentor-entity-card__eyebrow">
                  Тема {{ topic.ordinal }}
                </span>
                <h3 class="mentor-entity-card__title">
                  {{ topic.name }}
                </h3>
              </div>
            </div>

            <p
              v-if="topic.description"
              class="mentor-entity-card__description"
            >
              {{ topic.description }}
            </p>

            <div class="mentor-entity-card__actions">
              <UiButton
                size="sm"
                :to="{
                  name: 'mentor-questions',
                  query: routeQuery(topic.id),
                }"
              >
                Вопросы
              </UiButton>

              <UiButton
                size="sm"
                :to="{
                  name: 'mentor-assessment-create',
                  query: routeQuery(topic.id),
                }"
              >
                Создать ассессмент
              </UiButton>

              <UiActionMenu
                :items="topicActionItems(topic)"
                :aria-label="`Действия темы «${topic.name}»`"
              />
            </div>
          </article>
        </div>
      </div>
    </UiCard>

    <UiDialog
      v-model="topicDialogModel"
      :title="topicDialogTitle"
      width="38rem"
      :dismissable-mask="false"
    >
      <form
        ref="topicFormElement"
        class="mentor-stack"
        @submit.prevent="saveTopic"
      >
        <UiAlert
          v-if="formError"
          variant="danger"
          :message="formError"
        />

        <UiAlert
          variant="info"
          :message="
            selectedSkill
              ? `Тема будет сохранена в навыке «${selectedSkill.name}».`
              : 'Тема будет сохранена в текущем назначении наставника.'
          "
        />

        <div class="mentor-grid">
          <UiInput
            v-model="form.ordinal"
            @update:model-value="clearFormFieldError(formFieldErrors, formError, 'ordinal')"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'ordinal')"
            label="Порядок"
            type="number"
            min="1"
            step="1"
            :disabled="!canEdit || saving"
            required
          />

          <UiInput
            v-model="form.name"
            @update:model-value="clearFormFieldError(formFieldErrors, formError, 'name')"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'name')"
            label="Название темы"
            maxlength="200"
            :disabled="!canEdit || saving"
            required
          />
        </div>

        <UiTextarea
          v-model="form.description"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'description')"
            :error="apiFieldError({ fieldErrors: formFieldErrors }, 'description')"
          label="Описание"
          maxlength="2000"
          :rows="6"
          auto-resize
          :disabled="!canEdit || saving"
        />

        <div class="mentor-actions mentor-actions--mobile-stack mentor-topic-form__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="saving"
            @click="requestClose"
          />

          <UiButton
            type="submit"
            variant="primary"
            :label="isCreate ? 'Создать тему' : 'Сохранить изменения'"
            :loading="saving"
            loading-text="Сохранение..."
            :disabled="!canEdit"
          />
        </div>
      </form>
    </UiDialog>

    <UiUnsavedChangesConfirm
      v-model="confirmCloseVisible"
      :busy="saving"
      @continue="continueEditing"
      @discard="discardAndClose"
    />

    <UiDialog
      v-model="deleteConfirmVisible"
      title="Удалить тему?"
      width="31rem"
      :closable="deletingId === null"
      :close-on-escape="deletingId === null"
      :dismissable-mask="false"
    >
      <div class="mentor-stack">
        <UiAlert
          v-if="deleteError"
          variant="danger"
          :message="deleteError"
        />

        <p class="mentor-topic-delete-copy">
          Тема
          <strong>«{{ deleteTarget?.name }}»</strong>
          будет удалена. Если backend запрещает удаление темы, которая уже используется вопросами или ассессментами, сообщение об этом останется в этом окне.
        </p>
      </div>

      <template #footer>
        <div class="mentor-actions mentor-actions--mobile-stack mentor-topic-delete-actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="deletingId !== null"
            @click="closeDeleteDialog"
          />

          <UiButton
            variant="danger"
            label="Удалить тему"
            :loading="deletingId !== null"
            loading-text="Удаление..."
            @click="deleteTopic"
          />
        </div>
      </template>
    </UiDialog>
  </MentorPageShell>
</template>

<style scoped>
.mentor-topic-context {
  min-width: 0;

  display: grid;
  grid-template-columns:
    minmax(260px, 0.85fr)
    minmax(0, 1fr);
  gap: 14px;
  align-items: end;
}

.mentor-topic-context__actions {
  justify-content: flex-end;
}

.mentor-topic-form__actions,
.mentor-topic-delete-actions {
  justify-content: flex-end;
}

.mentor-topic-delete-copy {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 14px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.mentor-topic-delete-copy strong {
  color: var(--st-text);
}

@media (max-width: 900px) {
  .mentor-topic-context {
    grid-template-columns: 1fr;
  }

  .mentor-topic-context__actions {
    justify-content: flex-start;
  }
}

@media (max-width: 720px) {
  .mentor-topic-context__actions,
  .mentor-topic-context__actions > * {
    width: 100%;
  }

  .mentor-topic-form__actions,
  .mentor-topic-delete-actions {
    width: 100%;
  }
}
</style>
