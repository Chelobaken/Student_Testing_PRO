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
  articlesApi,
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
  useOverlayForm,
} from '@/components/ui'

import ArticleEditorDrawer from '@/components/mentor/ArticleEditorDrawer.vue'
import MentorPageShell from '@/components/mentor/MentorPageShell.vue'

import {
  useMentorSkills,
} from '@/composables/mentor/useMentorSkills'

import {
  useArticleSaveFlow,
} from '@/composables/articles/useArticleSaveFlow'

import {
  useArticleManagementData,
} from '@/composables/articles/useArticleManagementData'

import {
  useArticleMaterials,
} from '@/composables/articles/useArticleMaterials'

import {
  useArticleDrawerWorkspace,
} from '@/composables/articles/useArticleDrawerWorkspace'

import {
  useArticleDelete,
} from '@/composables/articles/useArticleDelete'

import {
  clearFormFieldError,
} from '@/utils/formErrorLifecycle'

import {
  useSkillCourseVersions,
} from '@/composables/course-templates/useSkillCourseVersions'

import {
  useAuthStore,
} from '@/stores/auth'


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
const formError = ref('')
const formFieldErrors = ref({})
const articleEditorDrawer = ref(null)
const notice = ref({
  type: 'info',
  message: '',
})

let articleEditorActions = null

const {
  courseVersions,
  loadCourseVersions,
  courseVersionById,
} = useSkillCourseVersions({
  selectedSkillId,
  selectedMembership,
  authStore,
})

async function openRouteArticle(article) {
  await articleEditorActions?.openEditArticle(article)
}

const {
  articles,
  availableAssessments,
  articleAssessmentsById,
  loading,
  searchQuery,
  visibilityFilter,
  assessmentFilter,
  versionFilter,
  versionFilterOptions,
  filterCourseVersionId,
  sortMode,
  visibilityOptions,
  assessmentFilterOptions,
  sortOptions,
  hasActiveFilters,
  filteredArticles,
  filterResultText,
  articleAssessments,
  articleAssessmentSummary,
  resetFilters,
  loadArticles,
  resetRouteArticleHandling,
  dispose: disposeArticleData,
} = useArticleManagementData({
  selectedMembership,
  selectedSkillId,
  route,
  notice,
  courseVersions,
  onOpenRouteArticle: openRouteArticle,
})

const courseVersionOptions = computed(() => [
  { value: 0, label: 'Без версии (статья навыка)' },
  ...courseVersions.value.map((version) => ({
    value: Number(version.id),
    label: `${version.label} — ${version.description}`,
  })),
])

const filterCourseVersion = computed(() => courseVersionById(filterCourseVersionId.value))

/** Фильтр по версии из ссылки «Статьи» на экране шаблонов курса. */
function applyRouteVersionFilter() {
  const routeVersionId = route.query.versionId

  if (routeVersionId && courseVersionById(routeVersionId)) {
    versionFilter.value = String(routeVersionId)
  }
}

async function loadArticleWorkspace({ openRouteArticle = false, applyRouteVersion = false } = {}) {
  await Promise.all([
    loadArticles({ openRouteArticle }),
    loadCourseVersions(),
  ])

  if (applyRouteVersion) {
    applyRouteVersionFilter()
  }
}

function articleToForm(article = null) {
  return {
    id: article?.id ?? null,
    title: article?.title ?? '',
    description: article?.description ?? '',
    body: article?.body ?? '',
    publicVisible: article ? Boolean(article.publicVisible) : true,
    assessmentIds: article
      ? articleAssessments(article.id).map((assessment) => Number(assessment.id))
      : [],
    // Новая статья создаётся в версии курса, выбранной в фильтре.
    courseVersionId: article
      ? Number(article.courseVersionId) || 0
      : filterCourseVersionId.value ?? 0,
  }
}

const {
  form,
  isOpen: articleDrawerOpen,
  isCreate,
  mode: articleFormMode,
  dirty: articleDirty,
  saving,
  confirmCloseVisible,
  openCreate,
  openEdit,
  closeImmediately,
  discardAndClose,
  continueEditing,
  beginSaving,
  finishSaving,
  failSaving,
} = useOverlayForm({
  createDefault: () => articleToForm(),
  mapEntity: articleToForm,
})

const articleId = computed(() => form.id)

const savedArticleBody = computed(() => (
  articles.value.find((article) => Number(article.id) === Number(form.id))?.body ?? ''
))

const {
  materials,
  pendingFiles,
  fileInputKey,
  loadingMaterials,
  pendingFilesDirty,
  materialDeleteTarget,
  materialDeleteConfirmVisible,
  deletingMaterialId,
  materialDeleteError,
  setPendingFiles,
  addScanFiles,
  removePendingFile,
  requestDeleteMaterial,
  closeMaterialDeleteDialog,
  resetMaterials,
  loadMaterials,
  deleteMaterial,
  downloadMaterial,
} = useArticleMaterials({
  articleId,
  articlesApi,
  ensureSelectedMembershipActive,
  formError,
  getApiErrorMessage,
})

async function focusArticleFormErrors() {
  await articleEditorDrawer.value
    ?.focusFirstInvalidField?.()
}

const {
  partialCreatePending,
  resetPartialCreate,
  saveArticle,
} = useArticleSaveFlow({
  form,
  formError,
  formFieldErrors,
  focusFormErrors:
    focusArticleFormErrors,
  articleFormMode,
  selectedSkill,
  selectedMembership,
  ensureSelectedMembershipActive,
  articles,
  articleAssessmentsById,
  pendingFiles,
  fileInputKey,
  notice,
  beginSaving,
  saving,
  finishSaving,
  failSaving,
  loadArticles,
  clearArticleDrawerState,
  articlesApi,
  getApiErrorMessage,
})

const canEdit = computed(() => Boolean(selectedMembership.value))

const contextHint = computed(() => {
  if (!selectedMembership.value) {
    return 'Выберите навык наставника. Статьи останутся на рабочей странице, а создание и редактирование открываются в боковой панели.'
  }

  if (!selectedSkill.value) {
    return 'Выбрано назначение наставника.'
  }

  return `Навык «${selectedSkill.value.name}». Статей в выбранном назначении: ${articles.value.length}.`
})

const drawerTitle = computed(() => {
  return isCreate.value ? 'Новая статья' : 'Редактирование статьи'
})

function routeQuery(articleId = null) {
  const query = {}

  if (selectedSkillId.value) {
    query.skillId = selectedSkillId.value
  }

  if (selectedMembership.value) {
    query.skillMembershipId = selectedMembership.value.id
  }

  if (articleId) {
    query.articleId = articleId
  }

  return query
}

function clearArticleDrawerState() {
  resetPartialCreate()
  resetMaterials()
  formError.value = ''
  formFieldErrors.value = {}
}

const {
  openCreateArticle,
  openEditArticle,
  requestArticleDrawerClose,
  handleArticleDrawerVisibility,
  discardArticleDrawer,
  closeArticleDrawerImmediately,
} = useArticleDrawerWorkspace({
  canEdit,
  saving,
  articleDirty,
  pendingFilesDirty,
  partialCreatePending,
  confirmCloseVisible,
  openCreate,
  openEdit,
  closeImmediately,
  discardAndClose,
  clearArticleDrawerState,
  loadMaterials,
  notice,
})

articleEditorActions = {
  openEditArticle,
}

const {
  deleteTarget,
  deleteConfirmVisible,
  deletingId,
  deleteError,
  requestDeleteArticle,
  closeDeleteDialog,
  deleteArticle,
} = useArticleDelete({
  form,
  articlesApi,
  ensureSelectedMembershipActive,
  closeArticleDrawerImmediately,
  loadArticles,
  notice,
  getApiErrorMessage,
})

watch(
  selectedMembershipId,
  () => {
    if (!initialized.value) {
      return
    }

    closeArticleDrawerImmediately()
    closeDeleteDialog()
    resetFilters()
    resetRouteArticleHandling()
    loadArticleWorkspace({ openRouteArticle: true })
  }
)

onBeforeUnmount(disposeArticleData)

onMounted(async () => {
  try {
    await loadMentorSkills({
      preferredSkillId: route.query.skillId,
      preferredMembershipId: route.query.skillMembershipId,
    })

    initialized.value = true

    if (selectedSkillId.value) {
      await loadArticleWorkspace({ openRouteArticle: true, applyRouteVersion: true })
    }

    if (!membershipOptions.value.length) {
      notice.value = {
        type: 'info',
        message: 'Нет навыков наставника для управления статьями.',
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
    title="Статьи навыка"
    subtitle="Просматривайте и фильтруйте статьи выбранного навыка. Создание, редактирование, материалы и связи с ассессментами открываются в боковой панели."
  >
    <UiAlert
      v-if="notice.message"
      :variant="notice.type"
      :message="notice.message"
      closable
      @close="notice.message = ''"
    />

    <UiCard
      title="Контекст статей"
      :description="contextHint"
    >
      <div class="mentor-article-context">
        <UiSelect
          v-model="selectedMembershipId"
          label="Навык наставника"
          :options="membershipOptions"
          placeholder="Выберите навык"
          :disabled="loadingSkills || !membershipOptions.length"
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
            :to="{
              name: 'mentor-questions',
              query: routeQuery(),
            }"
          >
            Все вопросы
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
      title="Статьи"
      :description="selectedSkill ? `Навык: ${selectedSkill.name}.` : 'Навык не выбран.'"
    >
      <div class="mentor-stack">
        <UiFilterBar
          v-model="searchQuery"
          search-placeholder="Название, описание, ассессмент, ID или номер статьи"
          :result-text="filterResultText"
          :reset-disabled="!hasActiveFilters"
          @reset="resetFilters"
        >
          <template #filters>
            <UiSelect
              v-model="visibilityFilter"
              label="Публикация"
              :options="visibilityOptions"
              size="sm"
            />

            <UiSelect
              v-model="assessmentFilter"
              label="Связанные ассессменты"
              :options="assessmentFilterOptions"
              size="sm"
            />
            <UiSelect
              v-if="courseVersions.length"
              v-model="versionFilter"
              label="Версия курса"
              :options="versionFilterOptions"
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
              label="Добавить статью"
              :disabled="!canEdit"
              @click="openCreateArticle"
            />
          </template>
        </UiFilterBar>

        <UiAlert
          v-if="filterCourseVersion"
          variant="info"
          :message="`Статьи версии «${filterCourseVersion.label}». Новая статья создаётся в этой версии. Команда, которой администратор выдал версию в нагрузке наставников, видит только её статьи (если команде не назначены отдельные статьи).`"
        />

        <UiLoadingState
          v-if="loading"
          compact
          label="Загрузка статей..."
        />

        <UiEmptyState
          v-else-if="!selectedMembership"
          description="Выберите навык наставника, чтобы открыть его статьи."
          compact
        />

        <UiEmptyState
          v-else-if="!articles.length"
          description="Для выбранного навыка пока нет статей. Добавьте первую статью кнопкой выше."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredArticles.length"
          description="По текущему поиску и фильтрам статьи не найдены."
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
            v-for="article in filteredArticles"
            :key="article.id"
            class="mentor-entity-card"
            :class="{
              'mentor-entity-card--selected':
                articleDrawerOpen && Number(form.id) === Number(article.id),
            }"
          >
            <div class="mentor-entity-card__header">
              <div class="mentor-entity-card__heading">
                <span class="mentor-entity-card__eyebrow">
                  Статья {{ article.ordinal }} · ID {{ article.id }}
                </span>

                <h3 class="mentor-entity-card__title">
                  {{ article.title }}
                </h3>
              </div>

              <span
                class="mentor-status"
                :class="{
                  'mentor-status--success': article.publicVisible,
                }"
              >
                {{ article.publicVisible ? 'Опубликована' : 'Скрыта' }}
              </span>
            </div>

            <p class="mentor-entity-card__description">
              {{ article.description || 'Описание пока не добавлено.' }}
            </p>

            <div
              v-if="article.courseVersionId"
              class="mentor-article-assessments-preview"
            >
              <span class="mentor-muted">Версия курса</span>
              <strong>{{ courseVersionById(article.courseVersionId)?.label || `Версия ${article.courseVersionId}` }}</strong>
            </div>

            <div class="mentor-article-assessments-preview">
              <span class="mentor-muted">Связанные ассессменты</span>
              <strong>{{ articleAssessmentSummary(article.id) }}</strong>
            </div>

            <div class="mentor-entity-card__actions">
              <UiButton
                size="sm"
                icon="pi pi-pencil"
                label="Изменить"
                @click="openEditArticle(article)"
              />

              <UiButton
                variant="secondary"
                size="sm"
                icon="pi pi-sparkles"
                label="Презентация"
                :to="{ name: 'mentor-article-presentation', params: { articleId: article.id } }"
              />

              <UiButton
                variant="danger"
                size="sm"
                icon="pi pi-trash"
                label="Удалить"
                :loading="deletingId === article.id"
                loading-text="Удаление..."
                @click="requestDeleteArticle(article)"
              />
            </div>
          </article>
        </div>
      </div>
    </UiCard>

    <ArticleEditorDrawer
      ref="articleEditorDrawer"
      :open="articleDrawerOpen"
      :title="drawerTitle"
      :form="form"
      :is-create="isCreate"
      :saving="saving"
      :form-error="formError"
      :form-field-errors="formFieldErrors"
      :available-assessments="availableAssessments"
      :course-version-options="courseVersionOptions"
      :materials="materials"
      :pending-files="pendingFiles"
      :file-input-key="fileInputKey"
      :loading-materials="loadingMaterials"
      :deleting-material-id="deletingMaterialId"
      @update:open="handleArticleDrawerVisibility"
      @dismiss-error="formError = ''"
      @field-change="clearFormFieldError(formFieldErrors, formError, $event)"
      @files-change="setPendingFiles"
      @attach-scans="addScanFiles"
      @remove-pending-file="removePendingFile"
      :saved-body="savedArticleBody"
      @download-material="downloadMaterial"
      @materials-changed="loadMaterials()"
      @request-delete-material="requestDeleteMaterial"
      @close="requestArticleDrawerClose"
      @save="saveArticle"
    />

    <UiUnsavedChangesConfirm
      v-model="confirmCloseVisible"
      :busy="saving"
      @continue="continueEditing"
      @discard="discardArticleDrawer"
    />

    <UiDialog
      v-model="deleteConfirmVisible"
      title="Удалить статью?"
      width="31rem"
      :close-on-escape="deletingId === null"
      :closable="deletingId === null"
    >
      <div class="mentor-stack">
        <p class="mentor-article-dialog-copy">
          Статья «{{ deleteTarget?.title }}» будет удалена. Это действие нельзя отменить.
        </p>

        <UiAlert
          v-if="deleteError"
          variant="danger"
          :message="deleteError"
        />
      </div>

      <template #footer>
        <div class="mentor-actions mentor-actions--mobile-stack">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="deletingId !== null"
            @click="closeDeleteDialog"
          />

          <UiButton
            variant="danger"
            :loading="deletingId !== null"
            loading-text="Удаление..."
            label="Удалить статью"
            @click="deleteArticle"
          />
        </div>
      </template>
    </UiDialog>

    <UiDialog
      v-model="materialDeleteConfirmVisible"
      title="Удалить материал?"
      width="31rem"
      :close-on-escape="deletingMaterialId === null"
      :closable="deletingMaterialId === null"
    >
      <div class="mentor-stack">
        <p class="mentor-article-dialog-copy">
          Файл «{{ materialDeleteTarget?.fileName || 'Материал без названия' }}» будет удалён из статьи.
        </p>

        <UiAlert
          v-if="materialDeleteError"
          variant="danger"
          :message="materialDeleteError"
        />
      </div>

      <template #footer>
        <div class="mentor-actions mentor-actions--mobile-stack">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="deletingMaterialId !== null"
            @click="closeMaterialDeleteDialog"
          />

          <UiButton
            variant="danger"
            :loading="deletingMaterialId !== null"
            loading-text="Удаление..."
            label="Удалить файл"
            @click="deleteMaterial"
          />
        </div>
      </template>
    </UiDialog>
  </MentorPageShell>
</template>

<style scoped>
.mentor-article-context {
  min-width: 0;
  display: grid;
  gap: 14px;
}

.mentor-article-assessments-preview {
  min-width: 0;
  padding: 9px 10px;
  display: grid;
  gap: 3px;
  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: 8px;
}

.mentor-article-assessments-preview strong {
  min-width: 0;
  color: var(--st-text);
  font-size: 12px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.mentor-article-dialog-copy {
  margin: 0;
  color: var(--st-text-secondary);
  line-height: 1.55;
}
</style>
