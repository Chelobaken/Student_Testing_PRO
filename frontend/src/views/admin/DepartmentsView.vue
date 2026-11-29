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
  departmentsApi,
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
  useAdminDepartmentsData,
} from '@/composables/admin/departments/useAdminDepartmentsData'

const {
  descriptionOptions,
  sortOptions,
  departments,
  loading,
  notice,
  searchQuery,
  descriptionFilter,
  sortMode,
  hasActiveFilters,
  filteredDepartments,
  filterResultText,
  showNotice,
  clearNotice,
  resetFilters,
  loadDepartments,
} = useAdminDepartmentsData()

const formError = ref('')
const formFieldErrors = ref({})
const departmentFormElement = ref(null)

const deleteTarget = ref(null)
const deleteConfirmVisible = ref(false)
const deletingId = ref(null)
const deleteError = ref('')

const {
  form,
  model: departmentDialogModel,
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
    code: '',
    description: '',
  }),
  mapEntity: (department) => ({
    id: department?.id ?? null,
    name: department?.name ?? '',
    code: department?.code ?? '',
    description: department?.description ?? '',
  }),
})

const departmentDialogTitle = computed(() => {
  return isCreate.value
    ? 'Новый департамент'
    : 'Редактирование департамента'
})

const canSubmit = computed(() => {
  return !departmentFormValidationMessage() && !saving.value
})

function departmentActionItems(department) {
  return [
    {
      label: 'Изменить',
      icon: 'pi pi-pencil',
      command: () => openEditDepartment(department),
    },
    {
      label: 'Удалить',
      icon: 'pi pi-trash',
      danger: true,
      command: () => requestDeleteDepartment(department),
    },
  ]
}

function openCreateDepartment() {
  formError.value = ''
  formFieldErrors.value = {}
  openCreate()
}

function openEditDepartment(department) {
  formError.value = ''
  formFieldErrors.value = {}
  openEdit(department)
}

function requestDeleteDepartment(department) {
  deleteTarget.value = department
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

function departmentFormValidationMessage() {
  const name = String(form.name ?? '').trim()
  const code = String(form.code ?? '').trim()
  const description = String(
    form.description ?? ''
  ).trim()

  if (!name) {
    return { field: 'name', message: 'Введите название департамента.' }
  }

  if (name.length > 200) {
    return { field: 'name', message: 'Название департамента не может быть длиннее 200 символов.' }
  }

  if (!code) {
    return { field: 'code', message: 'Введите код департамента.' }
  }

  if (code.length > 50) {
    return { field: 'code', message: 'Код департамента не может быть длиннее 50 символов.' }
  }

  if (description.length > 1000) {
    return { field: 'description', message: 'Описание департамента не может быть длиннее 1000 символов.' }
  }

  const normalizedCode = code.toLocaleLowerCase('ru-RU')
  const duplicate = departments.value.find((department) => {
    return String(department.code ?? '')
      .trim()
      .toLocaleLowerCase('ru-RU') === normalizedCode &&
      String(department.id) !== String(form.id ?? '')
  })

  if (duplicate) {
    return { field: 'code', message: `Департамент с кодом «${code}» уже существует.` }
  }

  return null
}

async function saveDepartment() {
  if (saving.value) {
    return
  }

  const validation = departmentFormValidationMessage()

  if (validation) {
    setFormFieldError(
      formFieldErrors,
      formError,
      validation.field,
      validation.message
    )

    await focusFirstInvalidField(
      departmentFormElement.value
    )
    return
  }

  beginSaving()
  formError.value = ''
  formFieldErrors.value = {}
  clearNotice()

  const payload = {
    name: String(form.name).trim(),
    code: String(form.code).trim(),
    description:
      String(form.description ?? '').trim() || null,
  }

  try {
    const editingId = form.id

    if (editingId) {
      await departmentsApi.update(
        editingId,
        payload
      )
    } else {
      await departmentsApi.create(payload)
    }

    await loadDepartments()
    finishSaving({ close: true })

    showNotice(
      'success',
      editingId
        ? 'Департамент обновлён.'
        : 'Департамент создан.'
    )
  } catch (error) {
    const presentation = presentApiError(
      error,
      {
        context: 'form',
        fallback: 'Не удалось сохранить департамент',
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
        departmentFormElement.value
      )
    }
  }
}

async function deleteDepartment() {
  const department = deleteTarget.value

  if (!department || deletingId.value !== null) {
    return
  }

  deletingId.value = department.id
  deleteError.value = ''
  clearNotice()

  try {
    await departmentsApi.remove(department.id)
    await loadDepartments()

    deleteConfirmVisible.value = false
    deleteTarget.value = null

    showNotice(
      'success',
      'Департамент удалён.'
    )
  } catch (error) {
    deleteError.value = presentApiError(
      error,
      {
        context: 'delete',
        fallback: 'Не удалось удалить департамент',
        codeMessages: {
          [API_ERROR_CODES.DEPARTMENT_HAS_DEPENDENCIES]:
            'Департамент используется связанными командами, навыками или другими данными и не может быть удалён.',
        },
        conflictMessage:
          'Департамент используется связанными командами, навыками или другими данными и не может быть удалён.',
        forbiddenMessage:
          'Недостаточно прав для удаления департамента.',
        notFoundMessage:
          'Департамент уже удалён или больше недоступен.',
      }
    ).message
  } finally {
    deletingId.value = null
  }
}

onMounted(loadDepartments)
</script>

<template>
  <AdminPageShell
    title="Департаменты"
    description="Управляйте департаментами и их основными данными."
  >
    <template #actions>
      <UiButton
        variant="secondary"
        size="sm"
        icon="pi pi-refresh"
        label="Обновить"
        :loading="loading"
        loading-text="Обновление..."
        @click="loadDepartments"
      />
    </template>

    <AdminNotice
      :type="notice.type"
      :message="notice.message"
      @close="clearNotice"
    />

    <UiCard
      title="Список департаментов"
      description="Поиск выполняется по названию, коду и описанию."
    >
      <div class="admin-departments-workspace">
        <UiFilterBar
          v-model="searchQuery"
          search-placeholder="Название, код или описание"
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
              label="Добавить департамент"
              @click="openCreateDepartment"
            />
          </template>
        </UiFilterBar>

        <UiLoadingState
          v-if="loading"
          compact
          label="Загрузка департаментов..."
        />

        <UiEmptyState
          v-else-if="!departments.length"
          description="Департаменты ещё не созданы. Добавьте первый департамент кнопкой выше."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredDepartments.length"
          description="По текущему поиску и фильтрам департаменты не найдены."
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
          class="admin-department-grid"
        >
          <article
            v-for="department in filteredDepartments"
            :key="department.id"
            class="admin-department-card"
          >
            <div class="admin-department-card__heading">
              <span class="admin-department-card__code">
                {{ department.code }}
              </span>

              <h2 class="admin-department-card__title">
                {{ department.name }}
              </h2>
            </div>

            <p class="admin-department-card__description">
              {{ department.description || 'Описание пока не добавлено.' }}
            </p>

            <div class="admin-department-card__actions">
              <UiActionMenu
                :items="departmentActionItems(department)"
                :aria-label="`Действия: ${department.name}`"
              />
            </div>
          </article>
        </div>
      </div>
    </UiCard>

    <UiDialog
      v-model="departmentDialogModel"
      :title="departmentDialogTitle"
      width="38rem"
      :dismissable-mask="false"
    >
      <form
        ref="departmentFormElement"
        class="admin-department-form"
        @submit.prevent="saveDepartment"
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
          label="Название департамента"
          maxlength="200"
          :disabled="saving"
          required
        />

        <UiInput
          v-model="form.code"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'code')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'code')"
          label="Код департамента"
          hint="Код должен быть уникальным. Например: fit."
          maxlength="50"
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

        <div class="admin-department-form__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="saving"
            @click="requestClose"
          />

          <UiButton
            type="submit"
            variant="primary"
            :label="isCreate ? 'Создать департамент' : 'Сохранить изменения'"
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
      title="Удалить департамент?"
      width="31rem"
      :closable="deletingId === null"
      :close-on-escape="deletingId === null"
      :dismissable-mask="false"
    >
      <div class="admin-department-delete">
        <UiAlert
          v-if="deleteError"
          variant="danger"
          :message="deleteError"
        />

        <p>
          Департамент
          <strong>«{{ deleteTarget?.name }}»</strong>
          будет удалён. Если департамент нельзя удалить из-за связанных команд, навыков или других данных, причина останется в этом окне.
        </p>
      </div>

      <template #footer>
        <div class="admin-department-delete__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="deletingId !== null"
            @click="closeDeleteDialog"
          />

          <UiButton
            variant="danger"
            label="Удалить департамент"
            :loading="deletingId !== null"
            loading-text="Удаление..."
            @click="deleteDepartment"
          />
        </div>
      </template>
    </UiDialog>
  </AdminPageShell>
</template>

<style scoped>
.admin-departments-workspace,
.admin-department-form,
.admin-department-delete {
  display: grid;
  gap: 14px;
}

.admin-department-grid {
  display: grid;
  grid-template-columns:
    repeat(auto-fit, minmax(min(100%, 300px), 1fr));
  gap: 12px;
}

.admin-department-card {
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

.admin-department-card__heading {
  min-width: 0;

  display: grid;
  gap: 6px;
}

.admin-department-card__code {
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
  overflow-wrap: anywhere;
}

.admin-department-card__title {
  margin: 0;

  font-size: 18px;
  line-height: 1.35;
  overflow-wrap: anywhere;
}

.admin-department-card__description {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.admin-department-card__actions,
.admin-department-form__actions,
.admin-department-delete__actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}

.admin-department-card__actions {
  margin-top: auto;
  padding-top: 2px;
}

.admin-department-delete p {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 14px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.admin-department-delete strong {
  color: var(--st-text);
}

@media (max-width: 640px) {
  .admin-department-card__actions,
  .admin-department-form__actions,
  .admin-department-delete__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .admin-department-card__actions > *,
  .admin-department-form__actions > *,
  .admin-department-delete__actions > * {
    width: 100%;
  }
}
</style>
