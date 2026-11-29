<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import {
  UiAlert,
  UiButton,
  UiCard,
  UiEmptyState,
  UiLoadingState,
  UiFilterBar,
  UiInput,
  UiSelect,
  UiStatGrid,
  UiStat,
} from '@/components/ui'
import MentorPageShell from '@/components/mentor/MentorPageShell.vue'
import { useAuthStore } from '@/stores/auth'
import { useMentorSkills } from '@/composables/mentor/useMentorSkills'
import { useMentorWorkloadData } from '@/composables/mentor/useMentorWorkloadData'
import { useMentorWorkloadPresentation } from '@/composables/mentor/useMentorWorkloadPresentation'
import { useCourseVersionNames } from '@/composables/course-templates/useCourseVersionNames'

const router = useRouter()
const authStore = useAuthStore()
const {
  skillMemberships,
  skills,
  loadMentorSkills,
} = useMentorSkills()

const workload = useMentorWorkloadData({
  skillMemberships,
  loadMentorSkills,
  authStore,
})
const {
  level,
  period,
  planYear,
  assignments,
  loadTypes,
  loading,
  notice,
  refreshAssignments,
} = workload

const { courseVersionName } = useCourseVersionNames(assignments)

const {
  searchQuery,
  skillFilter,
  teamFilter,
  loadTypeFilter,
  statusFilter,
  skillFilterOptions,
  teamFilterOptions,
  loadTypeFilterOptions,
  statusFilterOptions,
  hasActiveWorkspaceFilters,
  filteredAssignments,
  workloadResultText,
  periodLabel,
  skillCount,
  teamCount,
  totalHoursPerWeek,
  groupedAssignments,
  teamName,
  loadTypeName,
  statusLabel,
  statusClass,
  formatHours,
  resetWorkspaceFilters,
} = useMentorWorkloadPresentation({
  skillMemberships,
  skills,
  assignments,
  loadTypes,
  level,
  period,
  planYear,
})

const courseOptions = [1, 2, 3, 4, 5, 6].map((value) => ({
  value,
  label: `${value} курс`,
}))
const periodOptions = [
  { value: 1, label: '1' },
  { value: 2, label: '2' },
]

function skillRoute(team) {
  if (!team.skillId) {
    return null
  }

  return {
    name: 'skill-details',
    params: {
      skillId: team.skillId,
    },
  }
}

function workloadArticleRoute(team) {
  if (
    !team.skillId ||
    !team.skillMembershipId
  ) {
    return null
  }

  return {
    name: 'mentor-articles',
    query: {
      skillId: team.skillId,
      skillMembershipId:
        team.skillMembershipId,
    },
  }
}

function openRoute(route) {
  if (!route) {
    return
  }

  router.push(route)
}

onMounted(workload.initialize)
onBeforeUnmount(workload.dispose)
</script>

<template>
  <MentorPageShell
    title="Моя нагрузка"
    subtitle="Просматривайте назначенную нагрузку наставников по навыкам, командам и периодам."
  >
    <template #actions>
      <UiButton
        size="sm"
        :loading="loading"
        loading-text="Обновление..."
        @click="refreshAssignments"
      >
        Обновить
      </UiButton>
    </template>

    <UiAlert
      v-if="notice.message"
      :variant="notice.type"
      :message="notice.message"
      closable
      @close="notice.message = ''"
    />

    <UiStatGrid>
      <UiStat label="Период" :value="periodLabel" />
      <UiStat label="Навыков" :value="skillCount" />
      <UiStat label="Команд" :value="teamCount" />
      <UiStat
        label="Часов в неделю"
        :value="formatHours(totalHoursPerWeek)"
      />
    </UiStatGrid>

    <UiCard
      title="Период"
      description="Выберите учебный период для просмотра нагрузки."
    >
      <div class="mentor-grid mentor-grid--3">
        <UiSelect
          v-model="level"
          label="Курс"
          :options="courseOptions"
        />

        <UiSelect
          v-model="period"
          label="Период"
          :options="periodOptions"
        />

        <UiInput
          v-model="planYear"
          label="Плановый год"
          type="number"
          min="2000"
          step="1"
          required
        />
      </div>
    </UiCard>

    <UiCard
      title="Назначенная нагрузка"
      description="Нагрузка назначается администратором. Здесь доступен просмотр и фильтрация."
    >
      <div class="mentor-stack">
        <UiFilterBar
          v-if="assignments.length"
          v-model="searchQuery"
          search-placeholder="Навык, команда, тип нагрузки или примечание"
          :result-text="workloadResultText"
          :reset-disabled="!hasActiveWorkspaceFilters"
          @reset="resetWorkspaceFilters"
        >
          <template #filters>
            <UiSelect
              v-model="skillFilter"
              label="Навык"
              :options="skillFilterOptions"
              size="sm"
            />

            <UiSelect
              v-model="teamFilter"
              label="Команда"
              :options="teamFilterOptions"
              size="sm"
            />

            <UiSelect
              v-model="loadTypeFilter"
              label="Тип нагрузки"
              :options="loadTypeFilterOptions"
              size="sm"
            />

            <UiSelect
              v-model="statusFilter"
              label="Статус"
              :options="statusFilterOptions"
              size="sm"
            />
          </template>
        </UiFilterBar>

      <UiLoadingState
        v-if="loading"
        compact
        label="Загрузка назначенной нагрузки..."
      />

      <UiEmptyState
        v-else-if="!skillMemberships.length"
        description="У наставника пока нет активных назначений на навыки."
        compact
      />

      <UiEmptyState
        v-else-if="!assignments.length"
        description="По выбранному периоду нагрузка наставников не найдена."
        compact
      />

      <UiEmptyState
        v-else-if="!filteredAssignments.length"
        description="По текущему поиску и фильтрам записи нагрузки не найдены."
        compact
      >
        <template #actions>
          <UiButton
            variant="secondary"
            size="sm"
            label="Сбросить фильтры"
            @click="resetWorkspaceFilters"
          />
        </template>
      </UiEmptyState>

      <div
        v-else
        class="mentor-stack"
      >
        <section
          v-for="team in groupedAssignments"
          :key="team.skillMembershipId"
          class="mentor-workload-skill"
        >
          <div class="mentor-workload-skill__header">
            <div class="mentor-workload-skill__heading">
              <span class="mentor-muted">
                Нагрузка наставников
              </span>

              <h2 class="mentor-workload-skill__title">
                {{ team.skillName }}
              </h2>

              <span class="mentor-muted">
                {{ team.items.length }} {{ team.items.length === 1 ? 'запись' : 'записей' }} нагрузки
              </span>
            </div>

            <div class="mentor-actions">
              <UiButton
                size="sm"
                variant="secondary"
                :disabled="!skillRoute(team)"
                @click="openRoute(skillRoute(team))"
              >
                К навыку
              </UiButton>

              <UiButton
                size="sm"
                variant="secondary"
                :disabled="!workloadArticleRoute(team)"
                @click="openRoute(workloadArticleRoute(team))"
              >
                Статьи
              </UiButton>
            </div>
          </div>

          <div class="mentor-entity-list">
            <article
              v-for="assignment in team.items"
              :key="assignment.id"
              class="mentor-entity-card"
            >
              <div class="mentor-entity-card__heading">
                <span class="mentor-entity-card__eyebrow">
                  {{ teamName(assignment) }}
                </span>

                <h3 class="mentor-entity-card__title">
                  {{ loadTypeName(assignment.loadTypeId) }}
                </h3>
              </div>

              <div class="mentor-workload-meta">
                <div class="mentor-workload-meta__item">
                  <span class="mentor-muted">Статус</span>
                  <span :class="statusClass(assignment.status)">
                    {{ statusLabel(assignment.status) }}
                  </span>
                </div>

                <div class="mentor-workload-meta__item">
                  <span class="mentor-muted">Часов в неделю</span>
                  <strong>{{ formatHours(assignment.hoursPerWeek) }}</strong>
                </div>

                <div class="mentor-workload-meta__item">
                  <span class="mentor-muted">Курс</span>
                  <strong>{{ assignment.level ?? level }}</strong>
                </div>

                <div class="mentor-workload-meta__item">
                  <span class="mentor-muted">Период</span>
                  <strong>{{ assignment.period }}</strong>
                </div>

                <div class="mentor-workload-meta__item">
                  <span class="mentor-muted">Плановый год</span>
                  <strong>{{ assignment.planYear }}</strong>
                </div>
              </div>

              <div
                v-if="assignment.courseVersionId"
                class="mentor-muted"
              >
                Версия курса: {{ courseVersionName(assignment.courseVersionId) }}
              </div>

              <p
                v-if="assignment.notes"
                class="mentor-workload-notes"
              >
                {{ assignment.notes }}
              </p>
            </article>
          </div>
        </section>
      </div>
      </div>
    </UiCard>
  </MentorPageShell>
</template>

<style scoped>
.mentor-workload-skill {
  min-width: 0;
  padding: 14px;

  display: grid;
  gap: 12px;

  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: 12px;
}

.mentor-workload-skill__header {
  min-width: 0;

  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.mentor-workload-skill__heading {
  min-width: 0;

  display: grid;
  gap: 4px;
}

.mentor-workload-skill__title {
  margin: 0;

  overflow-wrap: anywhere;

  font-size: 18px;
  line-height: 1.3;
}

.mentor-workload-meta {
  min-width: 0;

  display: grid;
  grid-template-columns:
    repeat(3, minmax(0, 1fr));
  gap: 9px;
}

.mentor-workload-meta__item {
  min-width: 0;
  padding: 9px 10px;

  display: grid;
  align-content: start;
  gap: 4px;

  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: 8px;
}

.mentor-workload-meta__item strong {
  overflow-wrap: anywhere;
}

.mentor-workload-notes {
  margin: 0;
  padding-top: 10px;

  color: var(--st-text-secondary);

  border-top: 1px solid var(--st-border);

  font-size: 13px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

@media (max-width: 900px) {
  .mentor-workload-meta {
    grid-template-columns:
      repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .mentor-workload-meta {
    grid-template-columns: 1fr;
  }

  .mentor-workload-skill__header .mentor-actions,
  .mentor-workload-skill__header .mentor-actions > * {
    width: 100%;
  }
}
</style>
