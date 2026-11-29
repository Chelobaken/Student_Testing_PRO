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
  UiTextarea,
} from '@/components/ui'

import {
  getApiErrorMessage,
  membershipsApi,
} from '@/api'

import {
  assignSkillToMentor,
} from '@/utils/mentorSkillAssignment'

import {
  useAdminMentorSkillsData,
} from '@/composables/admin/mentor-skills/useAdminMentorSkillsData'

const REMOVED_STATUS = 3

const notes = ref('')
const mutatingSkillId = ref(null)

const removeTarget = ref(null)
const removeConfirmVisible = ref(false)
const removeError = ref('')

const {
  sortOptions,
  mentors,
  skills,
  memberships,
  mentorId,
  searchQuery,
  sortMode,
  loadingBase,
  loadingMemberships,
  loading,
  notice,
  mentorOptions,
  selectedMentor,
  pausedMentorMemberships,
  assignedSkills,
  availableSkills,
  hasActiveFilters,
  filteredAssignedSkills,
  filteredAvailableSkills,
  filterResultText,
  showNotice,
  clearNotice,
  personName,
  resetFilters,
  loadBaseData,
  loadMemberships,
} = useAdminMentorSkillsData()

const saving = computed(() => {
  return mutatingSkillId.value !== null
})

function relationErrorMessage(
  error,
  fallback
) {
  const message = getApiErrorMessage(
    error,
    fallback
  )

  const normalized =
    message.toLowerCase()

  if (
    normalized.includes(
      'active skill membership already exists'
    )
  ) {
    return (
      'Этот навык уже назначен наставнику. ' +
      'Обновите страницу и повторите действие.'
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

async function addSkill(skill) {
  const targetMentorId =
    Number(mentorId.value)
  const skillId =
    Number(skill?.id)

  if (
    saving.value ||
    !Number.isInteger(
      targetMentorId
    ) ||
    targetMentorId <= 0 ||
    !Number.isInteger(skillId) ||
    skillId <= 0
  ) {
    return
  }

  mutatingSkillId.value = skillId
  clearNotice()

  try {
    const result =
      await assignSkillToMentor({
        api: membershipsApi,
        memberships:
          memberships.value,
        personId: targetMentorId,
        skillId,
        notes: notes.value,
      })

    if (
      Number(mentorId.value) !==
      targetMentorId
    ) {
      await loadMemberships()
      return
    }

    showNotice(
      'success',
      result.action === 'reactivated'
        ? `Назначение навыка «${skill.name}» восстановлено.`
        : `Навык «${skill.name}» назначен наставнику.`
    )

    notes.value = ''
    await loadMemberships()
  } catch (error) {
    if (
      Number(mentorId.value) !==
      targetMentorId
    ) {
      return
    }

    showNotice(
      'error',
      relationErrorMessage(
        error,
        'Не удалось назначить навык наставнику.'
      )
    )
  } finally {
    if (
      mutatingSkillId.value ===
      skillId
    ) {
      mutatingSkillId.value = null
    }
  }
}

async function removeSkill() {
  const targetMentorId =
    Number(mentorId.value)
  const target = removeTarget.value
  const membershipId = Number(
    target?.membership?.id
  )
  const skillId = Number(
    target?.id
  )

  if (
    saving.value ||
    !Number.isInteger(
      targetMentorId
    ) ||
    targetMentorId <= 0 ||
    !Number.isInteger(
      membershipId
    ) ||
    membershipId <= 0 ||
    !Number.isInteger(skillId) ||
    skillId <= 0
  ) {
    return
  }

  mutatingSkillId.value = skillId
  removeError.value = ''
  clearNotice()

  try {
    await membershipsApi
      .updateSkillMembershipStatus(
        membershipId,
        {
          status: REMOVED_STATUS,
        }
      )

    if (
      Number(mentorId.value) !==
      targetMentorId
    ) {
      await loadMemberships()
      return
    }

    removeConfirmVisible.value = false
    removeTarget.value = null

    showNotice(
      'success',
      `Навык «${target.name}» снят с наставника.`
    )

    await loadMemberships()
  } catch (error) {
    if (
      Number(mentorId.value) !==
      targetMentorId
    ) {
      return
    }

    removeError.value =
      relationErrorMessage(
        error,
        'Не удалось снять навык с наставника.'
      )
  } finally {
    if (
      mutatingSkillId.value ===
      skillId
    ) {
      mutatingSkillId.value = null
    }
  }
}

watch(
  mentorId,
  () => {
    closeRemoveConfirm()
    clearNotice()
  }
)

onMounted(async () => {
  await Promise.all([
    loadBaseData(),
    loadMemberships(),
  ])
})
</script>

<template>
  <AdminPageShell
    title="Наставники и навыки"
    description="Настраивайте навыки, которые закреплены за выбранным наставником."
  >
    <AdminNotice
      :type="notice.type"
      :message="notice.message"
      @close="clearNotice"
    />

    <UiCard
      title="Наставник"
      description="Выберите наставника, для которого нужно настроить список навыков."
    >
      <label class="mentor-skills__mentor-field">
        <span>Наставник</span>

        <UiSelect
          v-model="mentorId"
          :disabled="loading || saving"
          :options="mentorOptions"
          option-label="label"
          option-value="value"
          placeholder="Выберите наставника"
          :filter="true"
          filter-placeholder="Поиск по ФИО или email"
        />
      </label>

      <div
        v-if="selectedMentor"
        class="mentor-skills__context"
      >
        <UiTag
          :value="personName(selectedMentor)"
        />

        <UiTag
          variant="info"
          :value="`Назначено навыков: ${assignedSkills.length}`"
        />

        <UiTag
          v-if="pausedMentorMemberships.length"
          variant="warning"
          :value="`Приостановлено: ${pausedMentorMemberships.length}`"
        />
      </div>

      <UiEmptyState
        v-else-if="!loadingBase && !mentors.length"
        description="Наставники ещё не созданы или им не назначена соответствующая роль."
        compact
      />
    </UiCard>

    <template v-if="selectedMentor">
      <UiFilterBar
        v-model="searchQuery"
        aria-label="Фильтры навыков наставника"
        search-placeholder="Поиск по названию, описанию или примечанию"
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

      <div class="mentor-skills__columns">
        <UiCard
          title="Назначенные навыки"
          description="Активные навыки выбранного наставника."
        >
          <template #actions>
            <UiTag variant="info" :value="`Назначено · ${assignedSkills.length}`" />
          </template>
          <UiLoadingState
            v-if="loadingMemberships"
            compact
            label="Загрузка назначений..."
          />

          <UiEmptyState
            v-else-if="!assignedSkills.length"
            description="У наставника пока нет назначенных навыков."
            compact
          />

          <UiEmptyState
            v-else-if="!filteredAssignedSkills.length"
            description="Среди назначенных навыков ничего не найдено."
            compact
          />

          <div
            v-else
            class="mentor-skills__list"
          >
            <article
              v-for="skill in filteredAssignedSkills"
              :key="skill.membership.id"
              class="mentor-skills__item"
            >
              <div class="mentor-skills__item-copy">
                <div class="mentor-skills__item-heading">
                  <h3>{{ skill.name }}</h3>
                  <UiTag
                    value="Активно"
                    variant="success"
                  />
                </div>

                <p>
                  {{
                    skill.description ||
                    'Описание навыка не указано.'
                  }}
                </p>

                <p
                  v-if="skill.membership.notes"
                  class="mentor-skills__note"
                >
                  Примечание: {{ skill.membership.notes }}
                </p>
              </div>

              <UiButton
                variant="secondary"
                size="sm"
                label="Снять с наставника"
                icon="pi pi-times"
                :loading="mutatingSkillId === Number(skill.id)"
                loading-text="Снятие..."
                :disabled="saving"
                @click="requestRemoveSkill(skill)"
              />
            </article>
          </div>
        </UiCard>

        <UiCard
          title="Доступные навыки"
          description="Навыки, которые можно назначить или восстановить наставнику."
        >
          <template #actions>
            <UiTag variant="secondary" :value="`Доступно · ${availableSkills.length}`" />
          </template>
          <label class="mentor-skills__notes-field">
            <span>Примечание к новому назначению</span>

            <UiTextarea
              v-model="notes"
              :disabled="saving"
              maxlength="1000"
              placeholder="Необязательно. Применяется к следующему добавляемому навыку."
            />
          </label>

          <UiLoadingState
            v-if="loadingMemberships"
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
            description="Все навыки уже назначены этому наставнику."
            compact
          />

          <UiEmptyState
            v-else-if="!filteredAvailableSkills.length"
            description="Среди доступных навыков ничего не найдено."
            compact
          />

          <div
            v-else
            class="mentor-skills__list"
          >
            <article
              v-for="skill in filteredAvailableSkills"
              :key="skill.id"
              class="mentor-skills__item"
            >
              <div class="mentor-skills__item-copy">
                <div class="mentor-skills__item-heading">
                  <h3>{{ skill.name }}</h3>

                  <UiTag
                    v-if="skill.pausedMembership"
                    value="Приостановлено"
                    variant="warning"
                  />
                </div>

                <p>
                  {{
                    skill.description ||
                    'Описание навыка не указано.'
                  }}
                </p>

                <p
                  v-if="skill.pausedMembership?.notes"
                  class="mentor-skills__note"
                >
                  Сохранённое примечание: {{ skill.pausedMembership.notes }}
                </p>
              </div>

              <UiButton
                variant="primary"
                size="sm"
                :label="skill.pausedMembership ? 'Восстановить' : 'Добавить'"
                :icon="skill.pausedMembership ? 'pi pi-refresh' : 'pi pi-plus'"
                :loading="mutatingSkillId === Number(skill.id)"
                :loading-text="skill.pausedMembership ? 'Восстановление...' : 'Добавление...'"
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
      title="Снять навык с наставника?"
      width="30rem"
      :closable="!saving"
      :close-on-escape="!saving"
      @update:model-value="(visible) => {
        if (!visible) closeRemoveConfirm()
      }"
    >
      <div class="mentor-skills__confirm">
        <p>
          Навык
          <strong>«{{ removeTarget?.name }}»</strong>
          перестанет быть активным назначением наставника
          <strong>«{{ personName(selectedMentor) }}»</strong>.
        </p>

        <UiAlert
          variant="warning"
          message="Связь будет снята, но её история сохранится. При необходимости назначение можно будет восстановить позже."
        />

        <UiAlert
          v-if="removeError"
          variant="danger"
          :message="removeError"
        />
      </div>

      <template #footer>
        <div class="mentor-skills__dialog-actions">
          <UiButton
            variant="ghost"
            label="Отмена"
            :disabled="saving"
            @click="closeRemoveConfirm"
          />

          <UiButton
            variant="danger"
            label="Снять навык"
            icon="pi pi-times"
            :loading="saving"
            loading-text="Снятие..."
            @click="removeSkill"
          />
        </div>
      </template>
    </UiDialog>
  </AdminPageShell>
</template>

<style scoped>
.mentor-skills__mentor-field,
.mentor-skills__notes-field {
  display: grid;
  gap: 7px;
}

.mentor-skills__mentor-field {
  max-width: 520px;
}

.mentor-skills__mentor-field > span,
.mentor-skills__notes-field > span {
  color: var(--st-text);

  font-size: 13px;
  font-weight: var(--st-font-weight-bold);
}

.mentor-skills__context {
  margin-top: 12px;

  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.mentor-skills__columns {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  align-items: start;
}

.mentor-skills__notes-field {
  margin-bottom: 14px;
}

.mentor-skills__list {
  display: grid;
  gap: 10px;
}

.mentor-skills__item {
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

.mentor-skills__item-copy {
  min-width: 0;
}

.mentor-skills__item-heading {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.mentor-skills__item h3,
.mentor-skills__item p,
.mentor-skills__confirm p {
  margin: 0;
}

.mentor-skills__item h3 {
  color: var(--st-text);

  font-size: 15px;
  line-height: 1.35;
}

.mentor-skills__item p {
  margin-top: 5px;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.mentor-skills__item .mentor-skills__note {
  color: var(--st-text);
}

.mentor-skills__confirm {
  display: grid;
  gap: 14px;
}

.mentor-skills__dialog-actions {
  width: 100%;

  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
}

@media (max-width: 960px) {
  .mentor-skills__columns {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .mentor-skills__item {
    align-items: stretch;
    flex-direction: column;
  }

  .mentor-skills__item > :deep(.ui-button) {
    width: 100%;
  }

  .mentor-skills__dialog-actions,
  .mentor-skills__dialog-actions > :deep(.ui-button) {
    width: 100%;
  }
}
</style>
