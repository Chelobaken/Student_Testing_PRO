<script setup>
import {
  onMounted,
  ref,
  watch,
} from 'vue'

import AdminNotice from '@/components/admin/AdminNotice.vue'
import AdminPageShell from '@/components/admin/AdminPageShell.vue'
import AdminMentoringAssignmentDrawer from '@/components/admin/AdminMentoringAssignmentDrawer.vue'
import AdminLoadTypeManager from '@/components/admin/AdminLoadTypeManager.vue'

import {
  UiButton,
  UiCard,
  UiEmptyState,
  UiLoadingState,
  UiFilterBar,
  UiInput,
  UiSelect,
  UiStatGrid,
  UiStat,
  UiTag,
  UiUnsavedChangesConfirm,
} from '@/components/ui'

import {
  ADMIN_MENTORING_COURSE_OPTIONS as COURSE_OPTIONS,
  ADMIN_MENTORING_PERIOD_OPTIONS as PERIOD_OPTIONS,
  ADMIN_MENTORING_SORT_OPTIONS as SORT_OPTIONS,
  ADMIN_MENTORING_STATUS_LABELS as STATUS_LABELS,
  useAdminMentoringAssignmentsData,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentsData'

import {
  useAdminMentoringAssignmentEditor,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentEditor'

import {
  useAdminMentoringAssignmentMutations,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentMutations'

import {
  useAdminLoadTypeManager,
} from '@/composables/admin/mentoring-assignments/useAdminLoadTypeManager'


const {
  departmentSkills,
  teams,
  mentorMemberships,
  assignments,
  loadTypes,
  loadingBase,
  loadingContext,
  loadingAssignments,
  loading,
  initialized,
  context,
  searchQuery,
  skillFilter,
  mentorFilter,
  teamFilter,
  loadTypeFilter,
  statusFilter,
  sortMode,
  notice,
  selectedDepartment,
  departmentOptions,
  skillOptions,
  teamOptions,
  loadTypeOptions,
  assignmentSkillFilterOptions,
  assignmentMentorFilterOptions,
  assignmentTeamFilterOptions,
  assignmentLoadTypeFilterOptions,
  assignmentStatusFilterOptions,
  summary,
  hasActiveFilters,
  filteredAssignments,
  filterResultText,
  showNotice,
  clearNotice,
  resetFilters,
  mentorMembershipLabel,
  teamName,
  membershipById,
  loadTypeName,
  assignmentSkillName,
  mentorNameForAssignment,
  statusVariant,
  formatHours,
  assignmentPeriodLabel,
  reloadLoadTypes,
  loadBaseData,
  loadDepartmentContext,
  refreshAssignments,
  reloadAll,
} = useAdminMentoringAssignmentsData()

const {
  assignmentForm,
  assignmentDrawerModel,
  assignmentIsCreate,
  assignmentSaving,
  assignmentCloseConfirmVisible,
  assignmentFormError,
  teamSearchQuery,
  loadingCourseVersions,
  assignmentDrawerTitle,
  mentorOptionsForForm,
  filteredTeamsForCreate,
  courseVersionOptions,
  courseVersionWarning,
  teamHasConflict,
  teamConflictDescription,
  assignmentValidationMessage,
  openCreateAssignment,
  openEditAssignment,
  onAssignmentSkillChange,
  onAssignmentMentorChange,
  assignmentPayload,
  requestCloseAssignmentDrawer,
  discardAssignmentAndClose,
  continueAssignmentEditing,
  beginAssignmentSaving,
  finishAssignmentSaving,
  failAssignmentSaving,
} = useAdminMentoringAssignmentEditor({
  context,
  assignments,
  teams,
  mentorMemberships,
  loadTypes,
  membershipById,
  mentorMembershipLabel,
})

const {
  loadTypeForm,
  loadTypeDialogModel,
  loadTypeIsCreate,
  loadTypeDirty,
  loadTypeSaving,
  loadTypeCloseConfirmVisible,
  loadTypeFormError,
  loadTypeSearchQuery,
  loadTypeDialogTitle,
  loadTypeEditorTitle,
  filteredLoadTypes,
  openLoadTypeManager,
  startNewLoadType,
  editLoadType,
  cancelLoadTypeChanges,
  saveLoadType,
  continueLoadTypeEditing,
  discardLoadTypeAndClose,
} = useAdminLoadTypeManager({
  loadTypes,
  reloadLoadTypes,
  showNotice,
})

const {
  saveAssignment,
} = useAdminMentoringAssignmentMutations({
  assignmentForm,
  assignmentIsCreate,
  assignmentSaving,
  assignmentFormError,
  assignmentValidationMessage,
  assignmentPayload,
  beginAssignmentSaving,
  finishAssignmentSaving,
  failAssignmentSaving,
  assignments,
  teams,
  teamName,
  context,
  refreshAssignments,
  showNotice,
})

watch(
  () => context.departmentId,
  () => {
    if (!initialized.value) {
      return
    }

    loadDepartmentContext()
  }
)

watch(
  [
    () => context.level,
    () => context.period,
    () => context.planYear,
  ],
  () => {
    if (
      !initialized.value ||
      !context.departmentId
    ) {
      return
    }

    refreshAssignments()
  }
)

const advancedFiltersOpen = ref(false)

onMounted(async () => {
  await loadBaseData()
  initialized.value = true

  if (context.departmentId) {
    await loadDepartmentContext()
  }
})
</script>

<template>
  <AdminPageShell
    title="Нагрузка наставников"
    description="Настраивайте назначения наставников на команды: навык, тип нагрузки, часы, учебный период и статус."
  >
    <template #actions>
      <UiButton
        variant="primary"
        icon="pi pi-plus"
        label="Добавить нагрузку"
        :disabled="
          loading ||
          !selectedDepartment ||
          !departmentSkills.length ||
          !teams.length
        "
        @click="openCreateAssignment"
      />

      <UiButton
        variant="secondary"
        icon="pi pi-tags"
        label="Типы нагрузки"
        :disabled="loading || assignmentDrawerModel"
        @click="openLoadTypeManager"
      />

      <UiButton
        variant="ghost"
        icon="pi pi-refresh"
        label="Обновить"
        :disabled="loading || assignmentDrawerModel"
        @click="reloadAll"
      />
    </template>

    <AdminNotice
      :type="notice.type"
      :message="notice.message"
      @close="clearNotice"
    />

    <UiCard
      title="Учебный период"
      description="Контекст ограничивает список нагрузки. Период конкретного назначения можно изменить в боковой панели."
    >
      <div class="admin-form-grid admin-form-grid--4">
        <UiSelect
          v-model="context.departmentId"
          label="Департамент"
          :options="departmentOptions"
          placeholder="Выберите департамент"
          :filter="true"
          filter-placeholder="Поиск департамента"
          :disabled="loadingBase || assignmentDrawerModel"
        />

        <UiSelect
          v-model="context.level"
          label="Курс"
          :options="COURSE_OPTIONS"
          :disabled="assignmentDrawerModel"
        />

        <UiSelect
          v-model="context.period"
          label="Период"
          :options="PERIOD_OPTIONS"
          :disabled="assignmentDrawerModel"
        />

        <UiInput
          v-model="context.planYear"
          label="Плановый год"
          type="number"
          min="2000"
          step="1"
          placeholder="2026"
          :disabled="assignmentDrawerModel"
        />
      </div>
    </UiCard>

    <UiStatGrid class="workload-summary">
      <UiStat label="Назначений" :value="summary.assignments" />
      <UiStat label="Активных" :value="summary.active" />
      <UiStat
        label="Активных часов / нед."
        :value="formatHours(summary.hours)"
      />
      <UiStat label="Наставников" :value="summary.mentors" />
    </UiStatGrid>

    <UiCard
      title="Назначения"
      :description="selectedDepartment ? `Департамент: ${selectedDepartment.name}.` : 'Выберите департамент.'"
    >
      <div class="workload-stack">
        <UiFilterBar
          v-model="searchQuery"
          aria-label="Фильтры нагрузки наставников"
          search-placeholder="Навык, наставник, команда, тип или примечание"
          :result-text="filterResultText"
          :reset-disabled="!hasActiveFilters"
          @reset="resetFilters"
        >
          <template #filters>
            <UiSelect
              v-model="skillFilter"
              :options="assignmentSkillFilterOptions"
              aria-label="Фильтр по навыку"
              size="sm"
            />

            <UiSelect
              v-model="mentorFilter"
              :options="assignmentMentorFilterOptions"
              aria-label="Фильтр по наставнику"
              :filter="true"
              filter-placeholder="Поиск наставника"
              size="sm"
            />

            <template v-if="advancedFiltersOpen">
            <UiSelect
              v-model="teamFilter"
              :options="assignmentTeamFilterOptions"
              aria-label="Фильтр по команде"
              :filter="true"
              filter-placeholder="Поиск команды"
              size="sm"
            />

            <UiSelect
              v-model="loadTypeFilter"
              :options="assignmentLoadTypeFilterOptions"
              aria-label="Фильтр по типу нагрузки"
              size="sm"
            />

            <UiSelect
              v-model="statusFilter"
              :options="assignmentStatusFilterOptions"
              aria-label="Фильтр по статусу"
              size="sm"
            />

            <UiSelect
              v-model="sortMode"
              :options="SORT_OPTIONS"
              aria-label="Сортировка нагрузки"
              size="sm"
            />
            </template>
          </template>

          <template #actions>
            <UiButton
              variant="ghost"
              size="sm"
              icon="pi pi-sliders-h"
              :label="advancedFiltersOpen ? 'Скрыть дополнительные фильтры' : 'Дополнительные фильтры'"
              @click="advancedFiltersOpen = !advancedFiltersOpen"
            />
          </template>
        </UiFilterBar>

        <UiLoadingState
          v-if="loadingAssignments || loadingContext"
          compact
          label="Загрузка нагрузки наставников..."
        />

        <UiEmptyState
          v-else-if="!selectedDepartment"
          description="Выберите департамент, чтобы увидеть нагрузку наставников."
          compact
        />

        <UiEmptyState
          v-else-if="!assignments.length"
          description="Для выбранного департамента и периода нагрузка ещё не назначена."
          compact
        />

        <UiEmptyState
          v-else-if="!filteredAssignments.length"
          description="По текущим фильтрам назначения не найдены."
          compact
        />

        <div
          v-else
          class="workload-grid"
        >
          <UiCard
            v-for="assignment in filteredAssignments"
            :key="assignment.id"
            compact
          >
            <article class="workload-assignment">
              <div class="workload-assignment__header">
                <div class="workload-assignment__heading">
                  <h3>
                    {{ assignmentSkillName(assignment) }}
                  </h3>

                  <p>
                    {{ mentorNameForAssignment(assignment) }}
                  </p>
                </div>

                <div class="workload-assignment__tags">
                  <UiTag
                    :variant="statusVariant(assignment.status)"
                    :value="STATUS_LABELS[Number(assignment.status)] ?? 'Статус'"
                  />

                  <UiTag
                    variant="info"
                    :value="loadTypeName(assignment.loadTypeId)"
                  />
                </div>
              </div>

              <dl class="workload-assignment__meta">
                <div>
                  <dt>Команда</dt>
                  <dd>{{ teamName(assignment.teamId) }}</dd>
                </div>

                <div>
                  <dt>Часы в неделю</dt>
                  <dd>{{ formatHours(assignment.hoursPerWeek) }}</dd>
                </div>

                <div>
                  <dt>Период</dt>
                  <dd>{{ assignmentPeriodLabel(assignment) }}</dd>
                </div>

                <div>
                  <dt>Версия курса</dt>
                  <dd>
                    {{ assignment.courseVersionId ? 'Привязана' : 'Не выбрана' }}
                  </dd>
                </div>
              </dl>

              <p
                v-if="assignment.notes"
                class="workload-assignment__notes"
              >
                {{ assignment.notes }}
              </p>

              <div class="workload-assignment__actions">
                <UiButton
                  variant="secondary"
                  size="sm"
                  icon="pi pi-pencil"
                  label="Изменить"
                  @click="openEditAssignment(assignment)"
                />
              </div>
            </article>
          </UiCard>
        </div>
      </div>
    </UiCard>

    <AdminMentoringAssignmentDrawer
      v-model="assignmentDrawerModel"
      :title="assignmentDrawerTitle"
      :form="assignmentForm"
      :error="assignmentFormError"
      :load-types="loadTypes"
      :skill-options="skillOptions"
      :mentor-options="mentorOptionsForForm"
      :load-type-options="loadTypeOptions"
      :course-version-options="courseVersionOptions"
      :course-version-warning="courseVersionWarning"
      :team-options="teamOptions"
      :filtered-teams="filteredTeamsForCreate"
      :team-search-query="teamSearchQuery"
      :saving="assignmentSaving"
      :loading-course-versions="loadingCourseVersions"
      :is-create="assignmentIsCreate"
      :team-has-conflict="teamHasConflict"
      :team-conflict-description="teamConflictDescription"
      @update:team-search-query="teamSearchQuery = $event"
      @skill-change="onAssignmentSkillChange"
      @mentor-change="onAssignmentMentorChange"
      @request-close="requestCloseAssignmentDrawer"
      @save="saveAssignment"
    />

    <UiUnsavedChangesConfirm
      v-model="assignmentCloseConfirmVisible"
      :busy="assignmentSaving"
      @continue="continueAssignmentEditing"
      @discard="discardAssignmentAndClose"
    />

    <AdminLoadTypeManager
      v-model="loadTypeDialogModel"
      v-model:close-confirm-visible="loadTypeCloseConfirmVisible"
      :title="loadTypeDialogTitle"
      :editor-title="loadTypeEditorTitle"
      :form="loadTypeForm"
      :error="loadTypeFormError"
      :search-query="loadTypeSearchQuery"
      :filtered-load-types="filteredLoadTypes"
      :saving="loadTypeSaving"
      :is-create="loadTypeIsCreate"
      :dirty="loadTypeDirty"
      @update:search-query="loadTypeSearchQuery = $event"
      @start-new="startNewLoadType"
      @edit="editLoadType"
      @cancel="cancelLoadTypeChanges"
      @save="saveLoadType"
      @continue-editing="continueLoadTypeEditing"
      @discard="discardLoadTypeAndClose"
    />
  </AdminPageShell>
</template>

<style scoped>
.workload-stack {
  display: grid;
  gap: 16px;
}

.workload-grid {
  display: grid;
  grid-template-columns: repeat(
    auto-fill,
    minmax(330px, 1fr)
  );
  gap: 12px;
}

.workload-assignment {
  min-width: 0;
  height: 100%;

  display: flex;
  flex-direction: column;
  gap: 14px;
}

.workload-assignment__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.workload-assignment__heading {
  min-width: 0;
}

.workload-assignment__heading h3,
.workload-assignment__heading p {
  margin: 0;
}

.workload-assignment__heading h3 {
  color: var(--st-text);

  font-size: 17px;
  line-height: 1.35;
}

.workload-assignment__heading p {
  margin-top: 4px;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.45;
}

.workload-assignment__tags {
  max-width: 50%;

  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 6px;
}

.workload-assignment__meta {
  margin: 0;

  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.workload-assignment__meta > div {
  min-width: 0;
  padding: 10px;

  display: grid;
  gap: 3px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 9px;
}

.workload-assignment__meta dt {
  color: var(--st-text-secondary);

  font-size: 11px;
  font-weight: var(--st-font-weight-bold);
}

.workload-assignment__meta dd {
  margin: 0;

  color: var(--st-text);

  overflow-wrap: anywhere;

  font-size: 13px;
  font-weight: var(--st-font-weight-bold);
  line-height: 1.4;
}

.workload-assignment__notes {
  margin: 0;
  padding: 10px 12px;

  color: var(--st-text-secondary);
  background: var(--st-surface-muted);
  border-radius: 9px;

  overflow-wrap: anywhere;

  font-size: 13px;
  line-height: 1.5;
}

.workload-assignment__actions {
  margin-top: auto;

  display: flex;
  justify-content: flex-end;
}

@media (max-width: 640px) {
  .workload-grid,
  .workload-assignment__meta {
    grid-template-columns: 1fr;
  }

  .workload-assignment__header {
    flex-direction: column;
  }

  .workload-assignment__tags {
    max-width: none;
    justify-content: flex-start;
  }

  .workload-assignment__actions,
  .workload-assignment__actions > * {
    width: 100%;
  }
}
</style>
