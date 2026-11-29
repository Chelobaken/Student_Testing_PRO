<script setup>
import {
  computed,
  onMounted,
  ref,
} from 'vue'

import AdminNotice from '@/components/admin/AdminNotice.vue'
import AdminPageShell from '@/components/admin/AdminPageShell.vue'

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

import {
  API_ERROR_CODES,
  skillsApi,
} from '@/api'

import {
  apiFieldError,
  presentApiError,
} from '@/utils/apiErrorPresentation'

import {
  clearFormFieldError,
  focusFirstInvalidField,
  FORM_FIELD_ERROR_SUMMARY,
  setFormFieldError,
} from '@/utils/formErrorLifecycle'

import {
  useAdminSkillsData,
} from '@/composables/admin/skills/useAdminSkillsData'

const {
  descriptionOptions,
  sortOptions,
  skills,
  loading,
  notice,
  searchQuery,
  descriptionFilter,
  sortMode,
  hasActiveFilters,
  filteredSkills,
  filterResultText,
  showNotice,
  clearNotice,
  resetFilters,
  loadSkills,
} = useAdminSkillsData()

const formError = ref('')
const formFieldErrors = ref({})
const skillFormElement = ref(null)

const deleteTarget = ref(null)
const deleteConfirmVisible = ref(false)
const deletingId = ref(null)
const deleteError = ref('')

const {
  form,
  model: skillDialogModel,
  isCreate,
  saving,
  confirmCloseVisible,
  openCreate,
  openEdit,
  requestClose,
  discardAndClose,
  continueEditing,
  beginSaving,
  finishSaving,
  failSaving,
} = useOverlayForm({
  createDefault: () => ({
    id: null,
    name: '',
    description: '',
  }),
  mapEntity: (skill) => ({
    id: skill?.id ?? null,
    name: skill?.name ?? '',
    description: skill?.description ?? '',
  }),
})

const skillDialogTitle = computed(() => {
  return isCreate.value
    ? 'Новый навык'
    : 'Редактирование навыка'
})

const canSubmit = computed(() => {
  return !skillFormValidationMessage() && !saving.value
})

function skillActionItems(skill) {
  return [
    {
      label: 'Изменить',
      icon: 'pi pi-pencil',
      command: () => openEditSkill(skill),
    },
    {
      label: 'Удалить',
      icon: 'pi pi-trash',
      danger: true,
      command: () => requestDeleteSkill(skill),
    },
  ]
}

function openCreateSkill() {
  formError.value = ''
  formFieldErrors.value = {}
  openCreate()
}

function openEditSkill(skill) {
  formError.value = ''
  formFieldErrors.value = {}
  openEdit(skill)
}

function requestDeleteSkill(skill) {
  deleteTarget.value = skill
  deleteError.value = ''
  deleteConfirmVisible.value = true
}

function closeDeleteDialog() {
  if (deletingId.value !== null) {
    return
  }

  deleteConfirmVisible.value = false
  deleteTarget.value = null
  deleteError.value = ''
}

function skillFormValidationMessage() {
  const name = String(form.name ?? '').trim()
  const description = String(
    form.description ?? ''
  ).trim()

  if (!name) {
    return { field: 'name', message: 'Введите название навыка.' }
  }

  if (name.length > 200) {
    return { field: 'name', message: 'Название навыка не может быть длиннее 200 символов.' }
  }

  if (description.length > 1000) {
    return { field: 'description', message: 'Описание навыка не может быть длиннее 1000 символов.' }
  }

  const normalizedName = name.toLocaleLowerCase('ru-RU')
  const duplicate = skills.value.find((skill) => {
    return String(skill.name ?? '')
      .trim()
      .toLocaleLowerCase('ru-RU') === normalizedName &&
      String(skill.id) !== String(form.id ?? '')
  })

  if (duplicate) {
    return { field: 'name', message: `Навык «${name}» уже существует.` }
  }

  return null
}

async function saveSkill() {
  if (saving.value) {
    return
  }

  const validation = skillFormValidationMessage()

  if (validation) {
    setFormFieldError(
      formFieldErrors,
      formError,
      validation.field,
      validation.message
    )

    await focusFirstInvalidField(
      skillFormElement.value
    )
    return
  }

  beginSaving()
  formError.value = ''
  formFieldErrors.value = {}
  clearNotice()

  const payload = {
    name: String(form.name).trim(),
    description:
      String(form.description ?? '').trim() || null,
  }

  try {
    const editingId = form.id

    if (editingId) {
      await skillsApi.update(
        editingId,
        payload
      )
    } else {
      await skillsApi.create(payload)
    }

    await loadSkills()
    finishSaving({ close: true })

    showNotice(
      'success',
      editingId
        ? 'Навык обновлён.'
        : 'Навык создан.'
    )
  } catch (error) {
    const presentation = presentApiError(
      error,
      {
        context: 'form',
        fallback: 'Не удалось сохранить навык',
        forbiddenMessage:
          'Недостаточно прав для сохранения изменений.',
      }
    )

    formFieldErrors.value =
      presentation.fieldErrors

    formError.value =
      presentation.channel === 'field'
        ? FORM_FIELD_ERROR_SUMMARY
        : presentation.message
    failSaving()

    if (
      presentation.channel === 'field'
    ) {
      await focusFirstInvalidField(
        skillFormElement.value
      )
    }
  }
}

async function deleteSkill() {
  const skill = deleteTarget.value

  if (!skill || deletingId.value !== null) {
    return
  }

  deletingId.value = skill.id
  deleteError.value = ''
  clearNotice()

  try {
    await skillsApi.remove(skill.id)
    await loadSkills()

    deleteConfirmVisible.value = false
    deleteTarget.value = null

    showNotice(
      'success',
      'Навык удалён.'
    )
  } catch (error) {
    deleteError.value = presentApiError(
      error,
      {
        context: 'delete',
        fallback: 'Не удалось удалить навык',
        codeMessages: {
          [API_ERROR_CODES.SKILL_HAS_DEPENDENCIES]:
            'Навык используется департаментами, статьями, ассессментами или другими связанными данными и не может быть удалён.',
        },
        conflictMessage:
          'Навык используется департаментами, статьями, ассессментами или другими связанными данными и не может быть удалён.',
        forbiddenMessage:
          'Недостаточно прав для удаления навыка.',
        notFoundMessage:
          'Навык уже удалён или больше недоступен.',
      }
    ).message
  } finally {
    deletingId.value = null
  }
}

onMounted(loadSkills)
</script>

<template>
  <AdminPageShell
    title="Навыки"
    description="Управляйте справочником навыков и их описаниями."
  >
    <template #actions>
      <UiButton
        variant="secondary"
        size="sm"
        icon="pi pi-refresh"
        label="Обновить"
        :loading="loading"
        loading-text="Обновление..."
        @click="loadSkills"
      />
    </template>

    <AdminNotice
      :type="notice.type"
      :message="notice.message"
      @close="clearNotice"
    />

    <UiCard
      title="Справочник навыков"
      description="Поиск выполняется по названию и описанию. Привязка навыков к департаментам управляется в отдельном разделе."
    >
      <div class="admin-skills-workspace">
        <UiFilterBar
          v-model="searchQuery"
          search-placeholder="Название или описание"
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
              label="Добавить навык"
              @click="openCreateSkill"
            />
          </template>
        </UiFilterBar>

        <UiLoadingState
          v-if="loading"
          compact
          label="Загрузка навыков..."
        />

        <UiEmptyState
          v-else-if="!skills.length"
          description="Навыки ещё не созданы. Добавьте первый навык кнопкой выше."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredSkills.length"
          description="По текущему поиску и фильтрам навыки не найдены."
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
          class="admin-skill-grid"
        >
          <article
            v-for="skill in filteredSkills"
            :key="skill.id"
            class="admin-skill-card"
          >
            <div class="admin-skill-card__heading">
              <span class="admin-skill-card__eyebrow">
                Учебный навык
              </span>

              <h2 class="admin-skill-card__title">
                {{ skill.name }}
              </h2>
            </div>

            <p class="admin-skill-card__description">
              {{ skill.description || 'Описание пока не добавлено.' }}
            </p>

            <div class="admin-skill-card__actions">
              <UiActionMenu
                :items="skillActionItems(skill)"
                :aria-label="`Действия: ${skill.name}`"
              />
            </div>
          </article>
        </div>
      </div>
    </UiCard>

    <UiDialog
      v-model="skillDialogModel"
      :title="skillDialogTitle"
      width="38rem"
      :dismissable-mask="false"
    >
      <form
        ref="skillFormElement"
        class="admin-skill-form"
        @submit.prevent="saveSkill"
      >
        <UiAlert
          v-if="formError"
          variant="danger"
          :message="formError"
        />

        <UiInput
          v-model="form.name"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'name')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'name')"
          label="Название навыка"
          maxlength="200"
          :disabled="saving"
          required
        />

        <UiTextarea
          v-model="form.description"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'description')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'description')"
          label="Описание"
          maxlength="1000"
          :rows="6"
          auto-resize
          :disabled="saving"
        />

        <div class="admin-skill-form__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="saving"
            @click="requestClose"
          />

          <UiButton
            type="submit"
            variant="primary"
            :label="isCreate ? 'Создать навык' : 'Сохранить изменения'"
            :loading="saving"
            loading-text="Сохранение..."
            :disabled="!canSubmit"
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
      title="Удалить навык?"
      width="31rem"
      :closable="deletingId === null"
      :close-on-escape="deletingId === null"
      :dismissable-mask="false"
    >
      <div class="admin-skill-delete">
        <UiAlert
          v-if="deleteError"
          variant="danger"
          :message="deleteError"
        />

        <p>
          Навык
          <strong>«{{ deleteTarget?.name }}»</strong>
          будет удалён. Если удалить его нельзя из-за связанных департаментов, наставников, статей, ассессментов или других данных, причина останется в этом окне.
        </p>
      </div>

      <template #footer>
        <div class="admin-skill-delete__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="deletingId !== null"
            @click="closeDeleteDialog"
          />

          <UiButton
            variant="danger"
            label="Удалить навык"
            :loading="deletingId !== null"
            loading-text="Удаление..."
            @click="deleteSkill"
          />
        </div>
      </template>
    </UiDialog>
  </AdminPageShell>
</template>

<style scoped>
.admin-skills-workspace,
.admin-skill-form,
.admin-skill-delete {
  display: grid;
  gap: 14px;
}

.admin-skill-grid {
  display: grid;
  grid-template-columns:
    repeat(auto-fit, minmax(min(100%, 300px), 1fr));
  gap: 12px;
}

.admin-skill-card {
  min-width: 0;
  padding: 15px;

  display: grid;
  align-content: start;
  gap: 13px;

  color: var(--st-text);
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 12px;
}

.admin-skill-card__heading {
  min-width: 0;

  display: grid;
  gap: 6px;
}

.admin-skill-card__eyebrow {
  width: fit-content;
  max-width: 100%;
  padding: 4px 8px;

  color: var(--st-primary);
  background: var(--st-primary-soft);
  border-radius: 999px;

  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
  line-height: 1.25;
  letter-spacing: 0.04em;
}

.admin-skill-card__title {
  margin: 0;

  font-size: 18px;
  line-height: 1.35;
  overflow-wrap: anywhere;
}

.admin-skill-card__description {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.admin-skill-card__actions,
.admin-skill-form__actions,
.admin-skill-delete__actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}

.admin-skill-card__actions {
  margin-top: auto;
  padding-top: 2px;
}

.admin-skill-delete p {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 14px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.admin-skill-delete strong {
  color: var(--st-text);
}

@media (max-width: 640px) {
  .admin-skill-card__actions,
  .admin-skill-form__actions,
  .admin-skill-delete__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .admin-skill-card__actions > *,
  .admin-skill-form__actions > *,
  .admin-skill-delete__actions > * {
    width: 100%;
  }
}
</style>
