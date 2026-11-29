<script setup>
import {
  computed,
  onMounted,
  ref,
  watch,
} from 'vue'

import AdminNotice from '@/components/admin/AdminNotice.vue'
import AdminPageShell from '@/components/admin/AdminPageShell.vue'

import {
  UiAlert,
  UiButton,
  UiCard,
  UiDialog,
  UiEmptyState,
  UiLoadingState,
  UiFilterBar,
  UiSelect,
  UiTag,
} from '@/components/ui'

import {
  departmentsApi,
  getApiErrorMessage,
} from '@/api'

import {
  useAdminDepartmentSkillsData,
} from '@/composables/admin/department-skills/useAdminDepartmentSkillsData'

const {
  sortOptions,
  departments,
  skills,
  assignedSkills,
  departmentId,
  searchQuery,
  sortMode,
  loadingBase,
  loadingAssigned,
  loading,
  notice,
  departmentOptions,
  selectedDepartment,
  availableSkills,
  hasActiveFilters,
  filteredAssignedSkills,
  filteredAvailableSkills,
  filterResultText,
  resetFilters,
  showNotice,
  clearNotice,
  loadBaseData,
  loadAssignedSkills: loadDepartmentAssignedSkills,
} = useAdminDepartmentSkillsData()

const mutatingSkillId = ref(null)

const removeTarget = ref(null)
const removeConfirmVisible = ref(false)
const removeError = ref('')

const saving = computed(() => {
  return mutatingSkillId.value !== null
})

function relationErrorMessage(error, fallback) {
  const message = getApiErrorMessage(
    error,
    fallback
  )

  const normalized = message.toLowerCase()

  if (
    normalized.includes(
      'skill is already linked to department'
    )
  ) {
    return 'Этот навык уже назначен департаменту.'
  }

  if (
    normalized.includes(
      'mentoring assignments exist'
    )
  ) {
    return (
      'Нельзя убрать навык: он уже используется ' +
      'в нагрузке наставников этого департамента.'
    )
  }

  return message
}

function closeRemoveConfirm() {
  if (saving.value) {
    return
  }

  removeConfirmVisible.value = false
  removeTarget.value = null
  removeError.value = ''
}

function requestRemoveSkill(skill) {
  removeTarget.value = skill
  removeError.value = ''
  removeConfirmVisible.value = true
}

async function loadAssignedSkills() {
  closeRemoveConfirm()
  return loadDepartmentAssignedSkills()
}

async function addSkill(skill) {
  const targetDepartmentId =
    Number(departmentId.value)

  const skillId = Number(skill?.id)

  if (
    saving.value ||
    !Number.isInteger(targetDepartmentId) ||
    targetDepartmentId <= 0 ||
    !Number.isInteger(skillId) ||
    skillId <= 0
  ) {
    return
  }

  mutatingSkillId.value = skillId
  clearNotice()

  try {
    await departmentsApi.addSkill(
            targetDepartmentId,
            skillId
          )

    if (
      Number(departmentId.value) !==
      targetDepartmentId
    ) {
      return
    }

    showNotice(
      'success',
      `Навык «${skill.name}» добавлен департаменту.`
    )

    await loadAssignedSkills()
  } catch (error) {
    if (
      Number(departmentId.value) !==
      targetDepartmentId
    ) {
      return
    }

    showNotice(
      'error',
      relationErrorMessage(
        error,
        'Не удалось добавить навык департаменту.'
      )
    )
  } finally {
    if (mutatingSkillId.value === skillId) {
      mutatingSkillId.value = null
    }
  }
}

async function removeSkill() {
  const targetDepartmentId =
    Number(departmentId.value)

  const target = removeTarget.value
  const skillId = Number(target?.id)

  if (
    saving.value ||
    !Number.isInteger(targetDepartmentId) ||
    targetDepartmentId <= 0 ||
    !Number.isInteger(skillId) ||
    skillId <= 0
  ) {
    return
  }

  mutatingSkillId.value = skillId
  removeError.value = ''
  clearNotice()

  try {
    await departmentsApi.removeSkill(
            targetDepartmentId,
            skillId
          )

    if (
      Number(departmentId.value) !==
      targetDepartmentId
    ) {
      return
    }

    removeConfirmVisible.value = false
    removeTarget.value = null

    showNotice(
      'success',
      `Навык «${target.name}» больше не связан с департаментом.`
    )

    await loadAssignedSkills()
  } catch (error) {
    if (
      Number(departmentId.value) !==
      targetDepartmentId
    ) {
      return
    }

    removeError.value =
      relationErrorMessage(
        error,
        'Не удалось убрать навык из департамента.'
      )
  } finally {
    if (mutatingSkillId.value === skillId) {
      mutatingSkillId.value = null
    }
  }
}

watch(
  departmentId,
  loadAssignedSkills
)

onMounted(loadBaseData)
</script>

<template>
  <AdminPageShell
    title="Навыки департаментов"
    description="Управляйте навыками, которые доступны выбранному департаменту."
  >
    <AdminNotice
      :type="notice.type"
      :message="notice.message"
      @close="clearNotice"
    />

    <UiCard
      title="Департамент"
      description="Выберите департамент, для которого нужно настроить список навыков."
    >
      <label class="department-skills__department-field">
        <span>Департамент</span>

        <UiSelect
          v-model="departmentId"
          :disabled="loading || saving"
          :options="departmentOptions"
          option-label="label"
          option-value="value"
          placeholder="Выберите департамент"
        />
      </label>

      <div
        v-if="selectedDepartment"
        class="department-skills__context"
      >
        <UiTag
          v-if="selectedDepartment.code"
          :value="selectedDepartment.code"
        />

        <UiTag
          variant="info"
          :value="`Назначено навыков: ${assignedSkills.length}`"
        />
      </div>

      <UiEmptyState
        v-else-if="!loadingBase && !departments.length"
        description="Департаменты ещё не созданы. Сначала добавьте департамент."
        compact
      />
    </UiCard>

    <template v-if="selectedDepartment">
      <UiFilterBar
        v-model="searchQuery"
        aria-label="Фильтры навыков департамента"
        search-placeholder="Поиск по названию или описанию"
        :result-text="filterResultText"
        :reset-disabled="!hasActiveFilters"
        @reset="resetFilters"
      >
        <template #filters>
          <UiSelect
            v-model="sortMode"
            :options="sortOptions"
            option-label="label"
            option-value="value"
            aria-label="Сортировка навыков"
          />
        </template>
      </UiFilterBar>

      <div class="department-skills__columns">
        <UiCard
          title="Назначенные навыки"
          description="Навыки, которые уже доступны этому департаменту."
        >
          <template #actions>
            <UiTag variant="info" :value="`Назначено · ${assignedSkills.length}`" />
          </template>
          <UiLoadingState
            v-if="loadingAssigned"
            compact
            label="Загрузка навыков департамента..."
          />

          <UiEmptyState
            v-else-if="!assignedSkills.length"
            description="Департаменту пока не назначено ни одного навыка."
            compact
          />

          <UiEmptyState
            v-else-if="!filteredAssignedSkills.length"
            description="Среди назначенных навыков ничего не найдено."
            compact
          />

          <div
            v-else
            class="department-skills__list"
          >
            <article
              v-for="skill in filteredAssignedSkills"
              :key="skill.id"
              class="department-skills__item"
            >
              <div class="department-skills__item-copy">
                <h3>{{ skill.name }}</h3>

                <p>
                  {{
                    skill.description ||
                    'Описание не указано.'
                  }}
                </p>
              </div>

              <UiButton
                variant="secondary"
                size="sm"
                label="Убрать из департамента"
                icon="pi pi-times"
                :loading="mutatingSkillId === Number(skill.id)"
                loading-text="Удаление..."
                :disabled="saving"
                @click="requestRemoveSkill(skill)"
              />
            </article>
          </div>
        </UiCard>

        <UiCard
          title="Доступные навыки"
          description="Навыки из справочника, которые ещё не связаны с департаментом."
        >
          <template #actions>
            <UiTag variant="secondary" :value="`Доступно · ${availableSkills.length}`" />
          </template>
          <UiLoadingState
            v-if="loadingAssigned"
            compact
            label="Загрузка доступных навыков..."
          />

          <UiEmptyState
            v-else-if="!skills.length"
            description="В справочнике пока нет навыков."
            compact
          />

          <UiEmptyState
            v-else-if="!availableSkills.length"
            description="Все навыки уже назначены этому департаменту."
            compact
          />

          <UiEmptyState
            v-else-if="!filteredAvailableSkills.length"
            description="Среди доступных навыков ничего не найдено."
            compact
          />

          <div
            v-else
            class="department-skills__list"
          >
            <article
              v-for="skill in filteredAvailableSkills"
              :key="skill.id"
              class="department-skills__item"
            >
              <div class="department-skills__item-copy">
                <h3>{{ skill.name }}</h3>

                <p>
                  {{
                    skill.description ||
                    'Описание не указано.'
                  }}
                </p>
              </div>

              <UiButton
                variant="primary"
                size="sm"
                label="Добавить"
                icon="pi pi-plus"
                :loading="mutatingSkillId === Number(skill.id)"
                loading-text="Добавление..."
                :disabled="saving"
                @click="addSkill(skill)"
              />
            </article>
          </div>
        </UiCard>
      </div>
    </template>

    <UiDialog
      v-model="removeConfirmVisible"
      title="Убрать навык из департамента?"
      width="30rem"
      :closable="!saving"
      :close-on-escape="!saving"
      @update:model-value="(visible) => {
        if (!visible) closeRemoveConfirm()
      }"
    >
      <div class="department-skills__confirm">
        <p>
          Навык
          <strong>«{{ removeTarget?.name }}»</strong>
          перестанет быть связан с департаментом
          <strong>«{{ selectedDepartment?.name }}»</strong>.
        </p>

        <UiAlert
          variant="warning"
          message="Если навык уже используется в нагрузке наставников, удалить эту связь не получится."
        />

        <UiAlert
          v-if="removeError"
          variant="danger"
          :message="removeError"
        />
      </div>

      <template #footer>
        <div class="department-skills__dialog-actions">
          <UiButton
            variant="ghost"
            label="Отмена"
            :disabled="saving"
            @click="closeRemoveConfirm"
          />

          <UiButton
            variant="danger"
            label="Убрать навык"
            icon="pi pi-times"
            :loading="saving"
            loading-text="Удаление..."
            @click="removeSkill"
          />
        </div>
      </template>
    </UiDialog>
  </AdminPageShell>
</template>

<style scoped>
.department-skills__department-field {
  max-width: 520px;

  display: grid;
  gap: 7px;
}

.department-skills__department-field > span {
  color: var(--st-text);

  font-size: 13px;
  font-weight: var(--st-font-weight-bold);
}

.department-skills__context {
  margin-top: 12px;

  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.department-skills__columns {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  align-items: start;
}

.department-skills__list {
  display: grid;
  gap: 10px;
}

.department-skills__item {
  min-width: 0;
  padding: 14px;

  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 10px;
}

.department-skills__item-copy {
  min-width: 0;
}

.department-skills__item h3,
.department-skills__item p,
.department-skills__confirm p {
  margin: 0;
}

.department-skills__item h3 {
  color: var(--st-text);

  font-size: 15px;
  line-height: 1.35;
}

.department-skills__item p {
  margin-top: 5px;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.department-skills__confirm {
  display: grid;
  gap: 14px;
}

.department-skills__confirm p {
  color: var(--st-text-secondary);

  line-height: 1.55;
}

.department-skills__dialog-actions {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}

@media (max-width: 960px) {
  .department-skills__columns {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .department-skills__department-field {
    max-width: none;
  }

  .department-skills__item {
    align-items: stretch;
    flex-direction: column;
  }

  .department-skills__item :deep(.st-ui-button) {
    width: 100%;
  }

  .department-skills__dialog-actions {
    flex-direction: column-reverse;
  }

  .department-skills__dialog-actions :deep(.st-ui-button) {
    width: 100%;
  }
}
</style>
