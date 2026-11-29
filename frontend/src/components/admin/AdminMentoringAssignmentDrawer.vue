<script setup>
import {
  UiAlert,
  UiButton,
  UiCard,
  UiCheckbox,
  UiDrawer,
  UiEmptyState,
  UiInput,
  UiSelect,
  UiTextarea,
} from '@/components/ui'

import {
  ADMIN_MENTORING_COURSE_OPTIONS as COURSE_OPTIONS,
  ADMIN_MENTORING_PERIOD_OPTIONS as PERIOD_OPTIONS,
  ADMIN_MENTORING_STATUS_OPTIONS as STATUS_OPTIONS,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentsData'

import {
  ADMIN_MENTORING_MAX_HOURS_PER_WEEK,
} from '@/composables/admin/mentoring-assignments/useAdminMentoringAssignmentEditor'

defineProps({
  modelValue: {
    type: Boolean,
    default: false,
  },
  title: {
    type: String,
    default: '',
  },
  form: {
    type: Object,
    required: true,
  },
  error: {
    type: String,
    default: '',
  },
  loadTypes: {
    type: Array,
    default: () => [],
  },
  skillOptions: {
    type: Array,
    default: () => [],
  },
  mentorOptions: {
    type: Array,
    default: () => [],
  },
  loadTypeOptions: {
    type: Array,
    default: () => [],
  },
  courseVersionWarning: {
    type: Object,
    default: null,
  },

  courseVersionOptions: {
    type: Array,
    default: () => [],
  },
  teamOptions: {
    type: Array,
    default: () => [],
  },
  filteredTeams: {
    type: Array,
    default: () => [],
  },
  teamSearchQuery: {
    type: String,
    default: '',
  },
  saving: {
    type: Boolean,
    default: false,
  },
  loadingCourseVersions: {
    type: Boolean,
    default: false,
  },
  isCreate: {
    type: Boolean,
    default: true,
  },
  teamHasConflict: {
    type: Function,
    default: () => false,
  },
  teamConflictDescription: {
    type: Function,
    default: () => '',
  },
})

const emit = defineEmits([
  'update:modelValue',
  'update:team-search-query',
  'skill-change',
  'mentor-change',
  'request-close',
  'save',
])

function updateModelValue(value) {
  emit('update:modelValue', value)
}
</script>

<template>
  <UiDrawer
    :model-value="modelValue"
    :title="title"
    width="48rem"
    @update:model-value="updateModelValue"
  >
    <div class="workload-drawer">
      <UiAlert
        v-if="error"
        variant="danger"
        :message="error"
      />

      <UiAlert
        v-if="!loadTypes.length"
        variant="warning"
        message="Сначала создайте хотя бы один тип нагрузки через действие «Типы нагрузки»."
      />

      <UiCard
        title="1. Что назначаем"
        description="Наставник выбирается среди активных назначений на выбранный навык."
        compact
      >
        <div class="admin-form-grid">
          <UiSelect
            v-model="form.skillId"
            label="Навык"
            :options="skillOptions"
            placeholder="Выберите навык"
            :filter="true"
            filter-placeholder="Поиск навыка"
            required
            :disabled="saving"
            @change="emit('skill-change')"
          />

          <UiSelect
            v-model="form.skillMembershipId"
            label="Наставник"
            :options="mentorOptions"
            placeholder="Выберите наставника"
            :filter="true"
            filter-placeholder="Поиск по ФИО или email"
            required
            :disabled="saving || !form.skillId"
            @change="emit('mentor-change')"
          />

          <UiSelect
            v-model="form.loadTypeId"
            label="Тип нагрузки"
            :options="loadTypeOptions"
            placeholder="Выберите тип нагрузки"
            :filter="true"
            filter-placeholder="Поиск типа"
            required
            :disabled="saving || !loadTypes.length"
          />

          <UiInput
            v-model="form.hoursPerWeek"
            label="Часы в неделю"
            type="number"
            min="0"
            :max="ADMIN_MENTORING_MAX_HOURS_PER_WEEK"
            step="0.25"
            placeholder="2.00"
            required
            :disabled="saving"
          />

          <UiSelect
            v-model="form.courseVersionId"
            label="Версия курса"
            :options="courseVersionOptions"
            placeholder="Без версии курса"
            :filter="true"
            filter-placeholder="Поиск версии"
            :disabled="saving || loadingCourseVersions || !form.skillMembershipId"
            hint="Необязательно. Показываются версии курса выбранного наставника по этому навыку."
          />

          <UiAlert
            v-if="courseVersionWarning"
            :variant="courseVersionWarning.variant"
            :message="courseVersionWarning.message"
          />

          <UiSelect
            v-model="form.status"
            label="Статус"
            :options="STATUS_OPTIONS"
            required
            :disabled="saving"
          />
        </div>
      </UiCard>

      <UiCard
        title="2. Учебный период"
        description="Изменение периода у существующего назначения может переместить его из текущего списка."
        compact
      >
        <div class="admin-form-grid admin-form-grid--3">
          <UiSelect
            v-model="form.level"
            label="Курс"
            :options="COURSE_OPTIONS"
            required
            :disabled="saving"
          />

          <UiSelect
            v-model="form.period"
            label="Период"
            :options="PERIOD_OPTIONS"
            required
            :disabled="saving"
          />

          <UiInput
            v-model="form.planYear"
            label="Плановый год"
            type="number"
            min="2000"
            step="1"
            required
            :disabled="saving"
          />
        </div>
      </UiCard>

      <UiCard
        v-if="isCreate"
        title="3. Кому назначаем"
        description="Можно создать одинаковую нагрузку сразу для нескольких команд департамента."
        compact
      >
        <UiInput
          :model-value="teamSearchQuery"
          label="Поиск команды"
          placeholder="Название или код команды"
          :disabled="saving"
          @update:model-value="emit('update:team-search-query', $event)"
        />

        <div
          v-if="filteredTeams.length"
          class="workload-team-picker"
        >
          <UiCheckbox
            v-for="team in filteredTeams"
            :key="team.id"
            v-model="form.teamIds"
            mode="multiple"
            :value="team.id"
            :label="team.name"
            :description="
              teamHasConflict(team.id)
                ? teamConflictDescription(team.id)
                : team.code || 'Доступна для назначения'
            "
            :disabled="
              saving ||
              (
                teamHasConflict(team.id) &&
                !form.teamIds.includes(team.id)
              )
            "
          />
        </div>

        <UiEmptyState
          v-else
          description="Команды по поиску не найдены."
          compact
        />
      </UiCard>

      <UiCard
        v-else
        title="3. Команда"
        description="Для одного существующего назначения выбирается одна команда."
        compact
      >
        <UiSelect
          v-model="form.teamId"
          label="Команда"
          :options="teamOptions"
          placeholder="Выберите команду"
          :filter="true"
          filter-placeholder="Поиск команды"
          required
          :disabled="saving"
        />
      </UiCard>

      <UiCard
        title="4. Дополнительно"
        description="Необязательные данные назначения."
        compact
      >
        <UiTextarea
          v-model="form.notes"
          label="Примечание"
          maxlength="1000"
          placeholder="Необязательное примечание к нагрузке"
          :disabled="saving"
        />
      </UiCard>
    </div>

    <template #footer>
      <div class="workload-drawer__footer">
        <UiButton
          variant="secondary"
          label="Отмена"
          :disabled="saving"
          @click="emit('request-close')"
        />

        <UiButton
          variant="primary"
          :label="isCreate ? 'Создать нагрузку' : 'Сохранить изменения'"
          :loading="saving"
          loading-text="Сохранение..."
          :disabled="saving || !loadTypes.length"
          @click="emit('save')"
        />
      </div>
    </template>
  </UiDrawer>
</template>

<style scoped>
.workload-drawer {
  display: grid;
  gap: 16px;
}

.workload-team-picker {
  max-height: 360px;
  overflow-y: auto;

  margin-top: 12px;

  display: grid;
  gap: 7px;
}

.workload-drawer__footer {
  width: 100%;

  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 640px) {
  .workload-drawer__footer,
  .workload-drawer__footer > * {
    width: 100%;
  }

  .workload-drawer__footer {
    flex-direction: column-reverse;
  }
}
</style>
