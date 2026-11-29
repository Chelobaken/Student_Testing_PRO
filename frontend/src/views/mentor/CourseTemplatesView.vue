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
  UiDialog,
  UiEmptyState,
  UiLoadingState,
  UiFilterBar,
  UiSelect,
  UiUnsavedChangesConfirm,
} from '@/components/ui'

import MentorPageShell from '@/components/mentor/MentorPageShell.vue'
import CourseTemplateEditorDrawer from '@/components/mentor/CourseTemplateEditorDrawer.vue'
import CourseVersionEditorDrawer from '@/components/mentor/CourseVersionEditorDrawer.vue'

import {
  useMentorSkills,
} from '@/composables/mentor/useMentorSkills'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  canCreateCourseTemplate,
} from '@/utils/courseTemplateContext'

import {
  useCourseTemplatesData,
} from '@/composables/course-templates/useCourseTemplatesData'

import {
  useCourseTemplateEditors,
} from '@/composables/course-templates/useCourseTemplateEditors'

import {
  useCourseTemplateMutations,
} from '@/composables/course-templates/useCourseTemplateMutations'

import {
  useCourseVersionUsage,
} from '@/composables/course-templates/useCourseVersionUsage'

const route = useRoute()
const authStore = useAuthStore()

const {
  loadingSkills,
  selectedMembershipId,
  selectedSkillId,
  selectedSkill,
  selectedMembership,
  membershipOptions,
  ensureSelectedMembershipActive,
  loadMentorSkills,
} = useMentorSkills()

const initialized = ref(false)

const notice = ref({
  type: 'info',
  message: '',
})

let courseTemplateEditors = null

function closeVersionDrawerForData() {
  courseTemplateEditors?.closeVersionDrawerImmediately()
}

function openRouteVersionForData(version) {
  courseTemplateEditors?.openEditVersion(version)
}

const {
  templates,
  versions,
  selectedTemplateId,
  selectedTemplate,
  loading,
  loadingVersions,
  handledRouteVersionKey,
  templateSearchQuery,
  templateVisibilityFilter,
  templateSortMode,
  versionSearchQuery,
  versionPublicationFilter,
  versionSortMode,
  templateVisibilityOptions,
  templateSortOptions,
  versionPublicationOptions,
  versionSortOptions,
  hasActiveTemplateFilters,
  filteredTemplates,
  hasActiveVersionFilters,
  filteredVersions,
  templateFilterResultText,
  versionFilterResultText,
  resetTemplateFilters,
  resetVersionFilters,
  loadTemplates,
  selectTemplate,
  loadVersions,
} = useCourseTemplatesData({
  selectedSkillId,
  selectedMembership,
  authStore,
  route,
  notice,
  beforeTemplateSelection: closeVersionDrawerForData,
  onOpenRouteVersion: openRouteVersionForData,
})

const templateCreationAllowed = computed(() => {
  return canCreateCourseTemplate({
    isAdmin: authStore.isAdminMode,
  })
})

const canWorkWithTemplates = computed(() => {
  return Boolean(selectedMembership.value && selectedSkillId.value)
})

courseTemplateEditors = useCourseTemplateEditors({
  versions,
  selectedTemplate,
  selectedSkillId,
  canWorkWithTemplates,
  templateCreationAllowed,
  notice,
})

const {
  templateOverlay,
  versionOverlay,
  templateFormError,
  versionFormError,
  templateDrawerTitle,
  versionDrawerTitle,
  closeTemplateDrawerImmediately,
  closeVersionDrawerImmediately,
  openCreateTemplate,
  openEditTemplate,
  requestTemplateDrawerClose,
  handleTemplateDrawerVisibility,
  discardTemplateDrawer,
  openCreateVersion,
  openEditVersion,
  requestVersionDrawerClose,
  handleVersionDrawerVisibility,
  discardVersionDrawer,
  templateValidationMessage,
  versionValidationMessage,
} = courseTemplateEditors

const contextHint = computed(() => {
  if (!selectedMembership.value) {
    return 'Выберите навык наставника. Шаблоны задают структуру курса, а версии используются при работе со статьями.'
  }

  if (!selectedSkill.value) {
    return 'Выбрано назначение наставника.'
  }

  return `Навык «${selectedSkill.value.name}». Шаблонов курса: ${templates.value.length}.`
})

function routeQuery(versionId = null) {
  const query = {}

  if (selectedSkillId.value) {
    query.skillId = selectedSkillId.value
  }

  if (selectedMembership.value) {
    query.skillMembershipId = selectedMembership.value.id
  }

  if (selectedTemplateId.value) {
    query.templateId = selectedTemplateId.value
  }

  if (versionId) {
    query.versionId = versionId
  }

  return query
}

const {
  publishingVersionId,
  deleteTarget,
  deleteConfirmVisible,
  deletingTemplateId,
  deleteError,
  requestDeleteTemplate,
  closeDeleteDialog,
  saveTemplate,
  deleteTemplate,
  saveVersion,
  publishConfirmTarget,
  requestPublishVersion,
  cancelPublishVersion,
  confirmPublishVersion,
} = useCourseTemplateMutations({
  selectedSkillId,
  selectedTemplateId,
  versions,
  templateOverlay,
  versionOverlay,
  templateFormError,
  versionFormError,
  templateCreationAllowed,
  templateValidationMessage,
  versionValidationMessage,
  ensureSelectedMembershipActive,
  loadTemplates,
  loadVersions,
  closeTemplateDrawerImmediately,
  closeVersionDrawerImmediately,
  notice,
})

const {
  usageOf,
  loadUsage,
} = useCourseVersionUsage({
  versions,
  selectedMembership,
})

// Число статей и выдача командам пересчитываются при каждой загрузке версий.
watch(versions, () => {
  loadUsage()
})

const currentlyPublishedVersion = computed(() => {
  return versions.value.find(
    (item) => item.published && Number(item.id) !== Number(publishConfirmTarget.value?.id)
  ) ?? null
})

watch(
  selectedMembershipId,
  () => {
    if (!initialized.value) {
      return
    }

    closeTemplateDrawerImmediately()
    closeVersionDrawerImmediately()
    closeDeleteDialog()
    resetTemplateFilters()
    resetVersionFilters()
    handledRouteVersionKey.value = ''
    loadTemplates()
  }
)

onMounted(async () => {
  try {
    await loadMentorSkills({
      preferredSkillId: route.query.skillId,
      preferredMembershipId: route.query.skillMembershipId,
    })

    initialized.value = true

    if (selectedSkillId.value) {
      await loadTemplates({ openRouteVersion: true })
    }

    if (!membershipOptions.value.length) {
      notice.value = {
        type: 'info',
        message: 'Нет навыков наставника для работы с шаблонами курса.',
      }
    }
  } catch (error) {
    notice.value = {
      type: 'danger',
      message: getApiErrorMessage(error, error.message),
    }
  }
})
</script>

<template>
  <MentorPageShell
    title="Шаблоны курса"
    subtitle="Просматривайте структуру курса на рабочей странице, а шаблоны и версии редактируйте в боковой панели."
  >
    <template #actions>
      <UiButton
        v-if="templateCreationAllowed"
        variant="primary"
        :disabled="!canWorkWithTemplates"
        @click="openCreateTemplate"
      >
        Добавить шаблон
      </UiButton>
    </template>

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
      <div class="mentor-grid mentor-template-context-grid">
        <UiSelect
          v-model="selectedMembershipId"
          label="Навык наставника"
          :options="membershipOptions"
          placeholder="Выберите навык"
          :disabled="loadingSkills || !membershipOptions.length"
        />

        <div class="mentor-template-context-actions">
          <UiButton
            variant="secondary"
            :disabled="!selectedMembership"
            :to="selectedMembership ? {
              name: 'mentor-topics',
              query: routeQuery(),
            } : undefined"
          >
            Темы навыка
          </UiButton>
        </div>
      </div>

      <UiAlert
        v-if="authStore.isAdminMode"
        class="mentor-template-admin-hint"
        variant="info"
        message="Администратор может просматривать и редактировать существующие шаблоны выбранного наставника. Создание шаблона от имени наставника backend не поддерживает."
      />
    </UiCard>

    <UiCard
      title="Шаблоны курса"
      description="Выберите шаблон, чтобы открыть его версии. Создание и редактирование выполняются в боковой панели."
    >
      <UiFilterBar
        v-model="templateSearchQuery"
        search-placeholder="Название или ID шаблона"
        :result-text="templateFilterResultText"
        :reset-disabled="!hasActiveTemplateFilters"
        @reset="resetTemplateFilters"
      >
        <template #filters>
          <UiSelect
            v-model="templateVisibilityFilter"
            :options="templateVisibilityOptions"
            aria-label="Видимость шаблона"
          />

          <UiSelect
            v-model="templateSortMode"
            :options="templateSortOptions"
            aria-label="Сортировка шаблонов"
          />
        </template>

        <template #actions>
          <UiButton
            v-if="templateCreationAllowed"
            size="sm"
            variant="primary"
            :disabled="!canWorkWithTemplates"
            @click="openCreateTemplate"
          >
            Добавить шаблон
          </UiButton>
        </template>
      </UiFilterBar>

      <UiLoadingState
        v-if="loading"
        compact
        label="Загрузка шаблонов..."
      />

      <UiEmptyState
        v-else-if="!selectedSkillId"
        description="Выберите навык наставника, чтобы открыть его шаблоны курса."
        compact
      />

      <UiEmptyState
        v-else-if="!templates.length"
        description="У выбранного навыка пока нет шаблонов курса."
        compact
      />

      <UiEmptyState
        v-else-if="!filteredTemplates.length"
        description="По выбранным фильтрам шаблоны не найдены."
        compact
      />

      <div
        v-else
        class="mentor-entity-list mentor-template-list"
      >
        <article
          v-for="courseTemplate in filteredTemplates"
          :key="courseTemplate.id"
          class="mentor-entity-card"
          :class="{
            'mentor-entity-card--selected':
              Number(selectedTemplateId) === Number(courseTemplate.id),
          }"
        >
          <div class="mentor-entity-card__header">
            <div class="mentor-entity-card__heading">
              <span class="mentor-entity-card__eyebrow">
                Шаблон курса
              </span>

              <h3 class="mentor-entity-card__title">
                {{ courseTemplate.name }}
              </h3>
            </div>

            <span
              class="mentor-status"
              :class="{
                'mentor-status--success': courseTemplate.publicVisible,
              }"
            >
              {{ courseTemplate.publicVisible ? 'Виден' : 'Черновик' }}
            </span>
          </div>

          <div class="mentor-entity-card__meta">
            <span>
              {{ Number(selectedTemplateId) === Number(courseTemplate.id)
                ? `${versions.length} версий загружено`
                : 'Откройте шаблон, чтобы посмотреть версии' }}
            </span>
          </div>

          <div class="mentor-entity-card__actions">
            <UiButton
              :variant="
                Number(selectedTemplateId) === Number(courseTemplate.id)
                  ? 'primary'
                  : 'secondary'
              "
              size="sm"
              @click="selectTemplate(courseTemplate.id)"
            >
              {{ Number(selectedTemplateId) === Number(courseTemplate.id) ? 'Версии открыты' : 'Открыть версии' }}
            </UiButton>

            <UiButton
              size="sm"
              @click="openEditTemplate(courseTemplate)"
            >
              Изменить
            </UiButton>

            <UiButton
              variant="danger"
              size="sm"
              :loading="deletingTemplateId === courseTemplate.id"
              loading-text="Удаление..."
              @click="requestDeleteTemplate(courseTemplate)"
            >
              Удалить
            </UiButton>
          </div>
        </article>
      </div>
    </UiCard>

    <UiCard
      v-if="selectedTemplate"
      title="Версии шаблона"
      :description="
        selectedTemplate
          ? `Шаблон «${selectedTemplate.name}». Управляйте его версиями и публикацией.`
          : 'Выберите шаблон курса выше.'
      "
    >
      <UiFilterBar
        v-model="versionSearchQuery"
        search-placeholder="Название, номер или описание версии"
        :result-text="versionFilterResultText"
        :reset-disabled="!hasActiveVersionFilters"
        :show-search="Boolean(selectedTemplate)"
        :show-reset="Boolean(selectedTemplate)"
        @reset="resetVersionFilters"
      >
        <template v-if="selectedTemplate" #filters>
          <UiSelect
            v-model="versionPublicationFilter"
            :options="versionPublicationOptions"
            aria-label="Публикация версии"
          />

          <UiSelect
            v-model="versionSortMode"
            :options="versionSortOptions"
            aria-label="Сортировка версий"
          />
        </template>

        <template #actions>
          <UiButton
            size="sm"
            variant="primary"
            :disabled="!selectedTemplate"
            @click="openCreateVersion"
          >
            Добавить версию
          </UiButton>
        </template>
      </UiFilterBar>

      <UiLoadingState
        v-if="loadingVersions"
        compact
        label="Загрузка версий..."
      />

      <UiEmptyState
        v-else-if="!versions.length"
        description="У выбранного шаблона пока нет версий."
        compact
      />

      <UiEmptyState
        v-else-if="!filteredVersions.length"
        description="По выбранным фильтрам версии не найдены."
        compact
      />

      <div
        v-else
        class="mentor-entity-list mentor-version-list"
      >
        <article
          v-for="version in filteredVersions"
          :key="version.id"
          class="mentor-entity-card"
        >
          <div class="mentor-entity-card__header">
            <div class="mentor-entity-card__heading">
              <span class="mentor-entity-card__eyebrow">
                Версия {{ version.versionNumber }}
              </span>

              <h3 class="mentor-entity-card__title">
                {{ version.title }}
              </h3>
            </div>

            <span
              class="mentor-status"
              :class="{
                'mentor-status--success': version.published,
              }"
            >
              {{ version.published ? 'Опубликована' : 'Черновик' }}
            </span>
          </div>

          <p class="mentor-entity-card__description">
            {{ version.description || 'Описание пока не добавлено.' }}
          </p>

          <div
            v-if="version.changeNotes"
            class="mentor-version-notes"
          >
            <span class="mentor-muted">Что изменилось</span>
            <p>{{ version.changeNotes }}</p>
          </div>

          <div
            v-if="usageOf(version.id)"
            class="mentor-version-notes"
          >
            <span class="mentor-muted">
              Статей в версии: {{ usageOf(version.id).articleCount ?? '—' }}
            </span>
            <p>
              {{ usageOf(version.id).teams.length
                ? `Выдана: ${usageOf(version.id).teams.join(', ')}`
                : 'Командам не выдана — версию выдаёт администратор в «Нагрузке наставников».' }}
            </p>
          </div>

          <UiAlert
            v-if="usageOf(version.id)?.emptyForTeams.length"
            variant="danger"
            :message="`В версии нет статей, поэтому сотрудники команд ${usageOf(version.id).emptyForTeams.join(', ')} сейчас не видят ни одной статьи навыка. Добавьте статьи в версию.`"
          />

          <div class="mentor-entity-card__actions">
            <UiButton
              size="sm"
              @click="openEditVersion(version)"
            >
              Изменить
            </UiButton>

            <UiButton
              :variant="version.published ? 'secondary' : 'primary'"
              size="sm"
              :loading="publishingVersionId === version.id"
              loading-text="Обновление..."
              @click="requestPublishVersion(version)"
            >
              {{ version.published ? 'Снять публикацию' : 'Опубликовать' }}
            </UiButton>

            <UiButton
              size="sm"
              variant="secondary"
              :to="{
                name: 'mentor-articles',
                query: routeQuery(version.id),
              }"
            >
              Статьи версии
            </UiButton>
          </div>
        </article>
      </div>
    </UiCard>

    <CourseTemplateEditorDrawer
      :open="templateOverlay.isOpen.value"
      :title="templateDrawerTitle"
      :form="templateOverlay.form"
      :saving="templateOverlay.saving.value"
      :form-error="templateFormError"
      :skill-label="selectedSkill?.name || 'Навык без названия'"
      @update:open="handleTemplateDrawerVisibility"
      @close="requestTemplateDrawerClose"
      @save="saveTemplate"
    />

    <CourseVersionEditorDrawer
      :open="versionOverlay.isOpen.value"
      :title="versionDrawerTitle"
      :form="versionOverlay.form"
      :is-create="versionOverlay.isCreate.value"
      :saving="versionOverlay.saving.value"
      :form-error="versionFormError"
      :template-label="selectedTemplate?.name || 'Не выбран'"
      @update:open="handleVersionDrawerVisibility"
      @close="requestVersionDrawerClose"
      @save="saveVersion"
    />

    <UiUnsavedChangesConfirm
      v-model="templateOverlay.confirmCloseVisible.value"
      :busy="templateOverlay.saving.value"
      @continue="templateOverlay.continueEditing"
      @discard="discardTemplateDrawer"
    />

    <UiUnsavedChangesConfirm
      v-model="versionOverlay.confirmCloseVisible.value"
      :busy="versionOverlay.saving.value"
      @continue="versionOverlay.continueEditing"
      @discard="discardVersionDrawer"
    />

    <UiDialog
      :model-value="deleteConfirmVisible"
      title="Удалить шаблон курса?"
      width="32rem"
      :closable="deletingTemplateId === null"
      :close-on-escape="deletingTemplateId === null"
      :dismissable-mask="false"
      @update:model-value="($event) => !$event && closeDeleteDialog()"
    >
      <div class="mentor-stack">
        <p class="mentor-confirm-text">
          Если у шаблона «{{ deleteTarget?.name }}» нет версий, он будет удалён. Если версии есть — шаблон станет скрытым, а версии, их статьи и выдача командам сохранятся.
        </p>

        <UiAlert
          v-if="deleteError"
          variant="danger"
          :message="deleteError"
        />
      </div>

      <template #footer>
        <div class="mentor-drawer-footer">
          <UiButton
            variant="secondary"
            :disabled="deletingTemplateId !== null"
            @click="closeDeleteDialog"
          >
            Отмена
          </UiButton>

          <UiButton
            variant="danger"
            :loading="deletingTemplateId !== null"
            loading-text="Удаление..."
            @click="deleteTemplate"
          >
            Удалить
          </UiButton>
        </div>
      </template>
    </UiDialog>
    <UiDialog
      :model-value="Boolean(publishConfirmTarget)"
      :title="`Опубликовать версию ${publishConfirmTarget?.versionNumber ?? ''}?`"
      width="32rem"
      @update:model-value="($event) => !$event && cancelPublishVersion()"
    >
      <p class="mentor-confirm-text">
        Сейчас опубликована версия {{ currentlyPublishedVersion?.versionNumber }} «{{ currentlyPublishedVersion?.title }}».
        У шаблона может быть только одна опубликованная версия, поэтому с неё публикация будет снята.
      </p>

      <template #footer>
        <div class="mentor-drawer-footer">
          <UiButton
            variant="secondary"
            @click="cancelPublishVersion"
          >
            Отмена
          </UiButton>

          <UiButton
            variant="primary"
            @click="confirmPublishVersion"
          >
            Опубликовать
          </UiButton>
        </div>
      </template>
    </UiDialog>
  </MentorPageShell>
</template>

<style scoped>
.mentor-template-context-grid {
  align-items: end;
}

.mentor-template-context-actions {
  display: flex;
  align-items: flex-end;
}

.mentor-template-admin-hint {
  margin-top: 12px;
}

.mentor-template-list,
.mentor-version-list {
  margin-top: 14px;
}

.mentor-version-notes {
  padding: 10px 12px;

  display: grid;
  gap: 4px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 8px;
}

.mentor-version-notes p,
.mentor-confirm-text {
  margin: 0;
  color: var(--st-text-secondary);
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.mentor-drawer-footer {
  width: 100%;

  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}

@media (max-width: 720px) {
  .mentor-template-context-actions,
  .mentor-template-context-actions > * {
    width: 100%;
  }

  .mentor-drawer-footer,
  .mentor-drawer-footer > * {
    width: 100%;
  }
}
</style>
