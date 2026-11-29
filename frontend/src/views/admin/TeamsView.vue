<script setup>
import {
  computed,
  onMounted,
  ref,
} from 'vue'

import AdminTeamMembersDrawer from '@/components/admin/AdminTeamMembersDrawer.vue'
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
  UiUnsavedChangesConfirm,
  useOverlayForm,
} from '@/components/ui'

import {
  API_ERROR_CODES,
  teamsApi,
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
  useAdminTeamsData,
} from '@/composables/admin/teams/useAdminTeamsData'

import {
  useAdminTeamMembers,
} from '@/composables/admin/teams/useAdminTeamMembers'



const {
  sortOptions,
  departments,
  teams,
  loading,
  notice,
  searchQuery,
  departmentFilter,
  sortMode,
  departmentOptions,
  departmentFilterOptions,
  hasActiveFilters,
  filteredTeams,
  filterResultText,
  showNotice,
  clearNotice,
  departmentName,
  resetFilters,
  loadData,
} = useAdminTeamsData()

const {
  membersDrawerVisible,
  membersTeam,
  membersLoading,
  memberSearch,
  addingPersonId,
  memberNotice,
  memberRemoveTarget,
  memberRemoveConfirmVisible,
  removingMembershipId,
  memberRemoveError,
  currentEmployeeMemberships,
  availableEmployees,
  filteredCurrentEmployeeMemberships,
  filteredAvailableEmployees,
  membersDrawerTitle,
  membersBusy,
  memberResultText,
  personById,
  personName,
  personContact,
  pausedEmployeeMembership,
  availableEmployeeActionLabel,
  clearMemberNotice,
  resetMemberSearch,
  openTeamMembers,
  resetMembersDrawer,
  addEmployeeToTeam,
  requestRemoveMember,
  closeMemberRemoveDialog,
  removeEmployeeFromTeam,
} = useAdminTeamMembers()

const formError = ref('')
const formFieldErrors = ref({})
const teamFormElement = ref(null)

const deleteTarget = ref(null)
const deleteConfirmVisible = ref(false)
const deletingId = ref(null)
const deleteError = ref('')


const {
  form,
  model: teamDialogModel,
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
    departmentId: '',
  }),
  mapEntity: (team) => ({
    id: team?.id ?? null,
    name: team?.name ?? '',
    code: team?.code ?? '',
    departmentId: team?.departmentId == null
      ? ''
      : String(team.departmentId),
  }),
})

const teamDialogTitle = computed(() => {
  return isCreate.value
    ? 'Новая команда'
    : 'Редактирование команды'
})

const canSubmit = computed(() => {
  return !teamFormValidationMessage() && !saving.value
})

function teamActionItems(team) {
  return [
    {
      label: 'Изменить',
      icon: 'pi pi-pencil',
      command: () => openEditTeam(team),
    },
    {
      label: 'Удалить',
      icon: 'pi pi-trash',
      danger: true,
      command: () => requestDeleteTeam(team),
    },
  ]
}

function openCreateTeam() {
  formError.value = ''
  formFieldErrors.value = {}
  openCreate()
}

function openEditTeam(team) {
  formError.value = ''
  formFieldErrors.value = {}
  openEdit(team)
}

function requestDeleteTeam(team) {
  deleteTarget.value = team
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

function teamFormValidationMessage() {
  const name = String(form.name ?? '').trim()
  const code = String(form.code ?? '').trim()
  const departmentId = Number(form.departmentId)

  if (!name) {
    return { field: 'name', message: 'Введите название команды.' }
  }

  if (name.length > 200) {
    return { field: 'name', message: 'Название команды не может быть длиннее 200 символов.' }
  }

  if (!code) {
    return { field: 'code', message: 'Введите код команды.' }
  }

  if (code.length > 50) {
    return { field: 'code', message: 'Код команды не может быть длиннее 50 символов.' }
  }

  if (!Number.isFinite(departmentId) || departmentId <= 0) {
    return { field: 'departmentId', message: 'Выберите департамент.' }
  }

  if (
    !departments.value.some(
      (department) => Number(department.id) === departmentId
    )
  ) {
    return { field: 'departmentId', message: 'Выбранный департамент больше недоступен. Обновите страницу и выберите другой.' }
  }

  const normalizedCode = code.toLocaleLowerCase('ru-RU')
  const duplicate = teams.value.find((team) => {
    return String(team.code ?? '')
      .trim()
      .toLocaleLowerCase('ru-RU') === normalizedCode &&
      String(team.id) !== String(form.id ?? '')
  })

  if (duplicate) {
    return { field: 'code', message: `Команда с кодом «${code}» уже существует.` }
  }

  return null
}

async function saveTeam() {
  if (saving.value) {
    return
  }

  const validation = teamFormValidationMessage()

  if (validation) {
    setFormFieldError(
      formFieldErrors,
      formError,
      validation.field,
      validation.message
    )

    await focusFirstInvalidField(
      teamFormElement.value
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
    departmentId: Number(form.departmentId),
  }

  try {
    const editingId = form.id

    if (editingId) {
      await teamsApi.update(
        editingId,
        payload
      )
    } else {
      await teamsApi.create(payload)
    }

    await loadData()
    finishSaving({ close: true })

    showNotice(
      'success',
      editingId
        ? 'Команда обновлена.'
        : 'Команда создана.'
    )
  } catch (error) {
    const presentation = presentApiError(
      error,
      {
        context: 'form',
        fallback: 'Не удалось сохранить команду',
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
        teamFormElement.value
      )
    }
  }
}

async function deleteTeam() {
  const team = deleteTarget.value

  if (!team || deletingId.value !== null) {
    return
  }

  deletingId.value = team.id
  deleteError.value = ''
  clearNotice()

  try {
    await teamsApi.remove(team.id)
    await loadData()

    deleteConfirmVisible.value = false
    deleteTarget.value = null

    showNotice(
      'success',
      'Команда удалена.'
    )
  } catch (error) {
    deleteError.value = presentApiError(
      error,
      {
        context: 'delete',
        fallback: 'Не удалось удалить команду',
        codeMessages: {
          [API_ERROR_CODES.TEAM_HAS_DEPENDENCIES]:
            'Команда используется назначениями, участниками, результатами или другими связанными данными и не может быть удалена.',
        },
        conflictMessage:
          'Команда используется назначениями, участниками, результатами или другими связанными данными и не может быть удалена.',
        forbiddenMessage:
          'Недостаточно прав для удаления команды.',
        notFoundMessage:
          'Команда уже удалена или больше недоступна.',
      }
    ).message
  } finally {
    deletingId.value = null
  }
}

onMounted(loadData)
</script>

<template>
  <AdminPageShell
    title="Команды"
    description="Просматривайте учебные команды, находите их по названию, коду или департаменту и редактируйте без ухода со страницы."
  >
    <template #actions>
      <UiButton
        variant="secondary"
        size="sm"
        icon="pi pi-refresh"
        label="Обновить"
        :loading="loading"
        loading-text="Обновление..."
        @click="loadData"
      />
    </template>

    <AdminNotice
      :type="notice.type"
      :message="notice.message"
      @close="clearNotice"
    />

    <UiCard
      title="Учебные команды"
      description="Каждая команда относится к департаменту. Поиск работает по названию, коду команды и названию департамента."
    >
      <div class="admin-teams-workspace">
        <UiFilterBar
          v-model="searchQuery"
          search-placeholder="Название, код или департамент"
          :result-text="filterResultText"
          :reset-disabled="!hasActiveFilters"
          @reset="resetFilters"
        >
          <template #filters>
            <UiSelect
              v-model="departmentFilter"
              label="Департамент"
              :options="departmentFilterOptions"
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
              label="Добавить команду"
              :disabled="!departments.length"
              @click="openCreateTeam"
            />
          </template>
        </UiFilterBar>

        <UiAlert
          v-if="!loading && !departments.length"
          variant="warning"
          message="Сначала создайте хотя бы один департамент — без департамента учебную команду создать нельзя."
        />

        <UiLoadingState
          v-if="loading"
          compact
          label="Загрузка команд..."
        />

        <UiEmptyState
          v-else-if="!teams.length"
          description="Команды ещё не созданы. Добавьте первую команду кнопкой выше."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredTeams.length"
          description="По текущему поиску и фильтрам команды не найдены."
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
          class="admin-team-grid"
        >
          <article
            v-for="team in filteredTeams"
            :key="team.id"
            class="admin-team-card"
          >
            <div class="admin-team-card__heading">
              <span class="admin-team-card__code">
                {{ team.code }}
              </span>

              <h2 class="admin-team-card__title">
                {{ team.name }}
              </h2>
            </div>

            <div class="admin-team-card__department">
              <span>Департамент</span>
              <strong>{{ departmentName(team.departmentId) }}</strong>
            </div>

            <div class="admin-team-card__actions">
              <UiButton
                variant="secondary"
                size="sm"
                icon="pi pi-users"
                label="Состав команды"
                @click="openTeamMembers(team)"
              />

              <UiActionMenu
                :items="teamActionItems(team)"
                :aria-label="`Действия команды «${team.name}»`"
              />
            </div>
          </article>
        </div>
      </div>
    </UiCard>

    <AdminTeamMembersDrawer
      v-model="membersDrawerVisible"
      :title="membersDrawerTitle"
      :busy="membersBusy"
      :loading="membersLoading"
      :notice="memberNotice"
      :search="memberSearch"
      :result-text="memberResultText"
      :current-memberships="currentEmployeeMemberships"
      :filtered-current-memberships="filteredCurrentEmployeeMemberships"
      :available-employees="availableEmployees"
      :filtered-available-employees="filteredAvailableEmployees"
      :adding-person-id="addingPersonId"
      :removing-membership-id="removingMembershipId"
      :remove-confirm-visible="memberRemoveConfirmVisible"
      :remove-error="memberRemoveError"
      :remove-target="memberRemoveTarget"
      :team="membersTeam"
      :person-by-id="personById"
      :person-name="personName"
      :person-contact="personContact"
      :paused-employee-membership="pausedEmployeeMembership"
      :available-employee-action-label="availableEmployeeActionLabel"
      @after-hide="resetMembersDrawer"
      @clear-notice="clearMemberNotice"
      @update:search="memberSearch = $event"
      @reset-search="resetMemberSearch"
      @add-employee="addEmployeeToTeam"
      @request-remove="requestRemoveMember"
      @close-remove="closeMemberRemoveDialog"
      @confirm-remove="removeEmployeeFromTeam"
    />

    <UiDialog
      v-model="teamDialogModel"
      :title="teamDialogTitle"
      width="38rem"
      :dismissable-mask="false"
    >
      <form
        ref="teamFormElement"
        class="admin-team-form"
        @submit.prevent="saveTeam"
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
          label="Название команды"
          maxlength="200"
          :disabled="saving"
          required
        />

        <UiInput
          v-model="form.code"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'code')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'code')"
          label="Код команды"
          maxlength="50"
          :disabled="saving"
          required
        />

        <UiSelect
          v-model="form.departmentId"
          @update:model-value="clearFormFieldError(formFieldErrors, formError, 'departmentId', 'department')"
          :error="apiFieldError({ fieldErrors: formFieldErrors }, 'departmentId', 'department')"
          label="Департамент"
          :options="departmentOptions"
          placeholder="Выберите департамент"
          :disabled="saving"
          required
        />

        <div class="admin-team-form__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="saving"
            @click="requestClose"
          />

          <UiButton
            type="submit"
            variant="primary"
            :label="isCreate ? 'Создать команду' : 'Сохранить изменения'"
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
      title="Удалить команду?"
      width="31rem"
      :closable="deletingId === null"
      :close-on-escape="deletingId === null"
      :dismissable-mask="false"
    >
      <div class="admin-team-delete">
        <UiAlert
          v-if="deleteError"
          variant="danger"
          :message="deleteError"
        />

        <p>
          Команда
          <strong>«{{ deleteTarget?.name }}»</strong>
          будет удалена. Если команда связана с сотрудниками, нагрузкой наставников, ассессментами или другими данными и удалить её нельзя, причина останется в этом окне.
        </p>
      </div>

      <template #footer>
        <div class="admin-team-delete__actions">
          <UiButton
            variant="secondary"
            label="Отмена"
            :disabled="deletingId !== null"
            @click="closeDeleteDialog"
          />

          <UiButton
            variant="danger"
            label="Удалить команду"
            :loading="deletingId !== null"
            loading-text="Удаление..."
            @click="deleteTeam"
          />
        </div>
      </template>
    </UiDialog>
  </AdminPageShell>
</template>

<style scoped>
.admin-teams-workspace,
.admin-team-form,
.admin-team-delete {
  display: grid;
  gap: 14px;
}

.admin-team-grid {
  display: grid;
  grid-template-columns:
    repeat(auto-fit, minmax(min(100%, 300px), 1fr));
  gap: 12px;
}

.admin-team-card {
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

.admin-team-card__heading {
  min-width: 0;

  display: grid;
  gap: 7px;
}

.admin-team-card__code {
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

.admin-team-card__title {
  margin: 0;

  font-size: 18px;
  line-height: 1.35;
  overflow-wrap: anywhere;
}

.admin-team-card__department {
  min-width: 0;
  padding: 10px 11px;

  display: grid;
  gap: 4px;

  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: 9px;
}

.admin-team-card__department span {
  color: var(--st-text-secondary);

  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
}

.admin-team-card__department strong {
  overflow-wrap: anywhere;
}

.admin-team-card__actions,
.admin-team-form__actions,
.admin-team-delete__actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}

.admin-team-card__actions {
  margin-top: auto;
  padding-top: 2px;
}

.admin-team-delete p {
  margin: 0;

  color: var(--st-text-secondary);

  font-size: 14px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.admin-team-delete strong {
  color: var(--st-text);
}

@media (max-width: 640px) {
  .admin-team-card__actions,
  .admin-team-form__actions,
  .admin-team-delete__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .admin-team-card__actions > *,
  .admin-team-form__actions > *,
  .admin-team-delete__actions > * {
    width: 100%;
  }

}
</style>
