<script setup>
import {
  computed,
  onMounted,
  ref,
} from 'vue'

import ResultAttemptCard from '@/components/results/ResultAttemptCard.vue'
import ResultsPageShell from '@/components/results/ResultsPageShell.vue'

import {
  UiAlert,
  UiButton,
  UiCard,
  UiEmptyState,
  UiLoadingState,
  UiSelect,
  UiStatGrid,
  UiStat,
} from '@/components/ui'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  useResultsFilters,
} from '@/composables/results/useResultsFilters'

import {
  useResultsData,
} from '@/composables/results/useResultsData'

import {
  useResultsContextOptions,
} from '@/composables/results/useResultsContextOptions'

import {
  attemptScoreSummary,
  bestAttempt,
} from '@/utils/resultScoring'

const authStore =
  useAuthStore()

const error = ref('')

const {
  skills,
  articles,
  assessments,
  teams,
  employees,
  skillId,
  articleId,
  assessmentId,
  teamId,
  employeeId,
  skillLabel,
  articleLabel,
  assessmentLabel,
  teamLabel,
  employeeLabel,
  resetAfterSkill,
  resetAfterArticle,
  resetAfterAssessment,
  resetAfterTeam,
  resetEmployeeSkill,
  resetInvalidEmployeeAssessment,
  setEmployeeAssessmentOptions,
  selectedEmployeeAssessmentIsValid,
  mentorParams,
  employeeParams,
} = useResultsFilters()

const mentorMode = computed(() => {
  return (
    authStore.isMentorMode ||
    authStore.isAdminMode
  )
})

const {
  loadingResults,
  resultData,
  invalidateResults,
  loadEmployeeContextResults,
  loadResults,
  onEmployeeAssessmentChange,
  disposeResultsData,
} = useResultsData({
  mentorMode,
  skillId,
  assessmentId,
  mentorParams,
  employeeParams,
  setEmployeeAssessmentOptions,
  selectedEmployeeAssessmentIsValid,
  resetInvalidEmployeeAssessment,
  error,
})

const {
  loadingInitial,
  loadingOptions,
  init,
  onSkillChange,
  onArticleChange,
  onAssessmentChange,
  onTeamChange,
} = useResultsContextOptions({
  authStore,
  mentorMode,
  skills,
  articles,
  assessments,
  teams,
  employees,
  skillId,
  articleId,
  assessmentId,
  teamId,
  resetAfterSkill,
  resetAfterArticle,
  resetAfterAssessment,
  resetAfterTeam,
  resetEmployeeSkill,
  invalidateResults,
  loadEmployeeContextResults,
  disposeResultsData,
  error,
})

const resultMode = computed(() => {
  return mentorMode.value
    ? 'mentor'
    : 'employee'
})

const pageSubtitle = computed(() => {
  if (mentorMode.value) {
    return (
      authStore.isAdminMode
        ? 'Администратор может выбрать любой навык, статью, ассессмент, команду и сотрудника.'
        : 'Выберите навык, статью, ассессмент, команду и сотрудника, чтобы получить результаты в виде раскрывающихся попыток.'
    )
  }

  return (
    'Ваши завершённые попытки и лучший результат по выбранному ассессменту.'
  )
})

const attempts = computed(() => {
  const value =
    resultData.value?.attempts

  return Array.isArray(value)
    ? value
    : []
})

const employeeComparableAttempts = computed(() => {
  if (mentorMode.value) {
    return []
  }

  if (assessmentId.value) {
    return attempts.value.filter(
      (attempt) =>
        String(attempt.assessmentId) ===
        String(assessmentId.value)
    )
  }

  const assessmentIds =
    new Set(
      attempts.value
        .map(
          (attempt) =>
            Number(
              attempt.assessmentId
            )
        )
        .filter(
          (id) =>
            Number.isInteger(id) &&
            id > 0
        )
    )

  /*
   * Не сравниваем результаты разных ассессментов. Без выбранного assessmentId
   * лучшая попытка определяется только если backend вернул попытки
   * одного ассессмента.
   */
  return assessmentIds.size <= 1
    ? attempts.value
    : []
})

const employeeBestAttempt = computed(() => {
  return bestAttempt(
    employeeComparableAttempts.value
  )
})

const employeeBestScore = computed(() => {
  return attemptScoreSummary(
    employeeBestAttempt.value
  )
})

const stats = computed(() => {
  if (mentorMode.value) {
    return (
      resultData.value?.stats ?? {
        total: 0,
        right: 0,
        percent: 0,
      }
    )
  }

  return (
    employeeBestAttempt.value
      ?.stats ?? {
      total: 0,
      right: 0,
      percent: 0,
    }
  )
})

const attemptCount = computed(() => {
  return (
    resultData.value
      ?.attemptCount ??
    attempts.value.length
  )
})

const displayedAttemptCount = computed(() => {
  if (mentorMode.value) {
    return attemptCount.value
  }

  return employeeBestAttempt.value
    ? employeeComparableAttempts.value.length
    : attemptCount.value
})

const displayedPercent = computed(() => {
  return mentorMode.value
    ? Number(stats.value.percent) || 0
    : employeeBestScore.value.percent
})

const breadcrumbs = computed(() => {
  const parts = []

  if (
    !mentorMode.value &&
    skillId.value
  ) {
    const skill =
      skills.value.find(
        (item) =>
          String(item.id) ===
          String(skillId.value)
      )

    if (skill) {
      parts.push(
        `Навык: ${
          skill.name ||
          'без названия'
        }`
      )
    }
  }

  if (
    resultData.value
      ?.selectedAssessmentName
  ) {
    parts.push(
      `Ассессмент: ${
        resultData.value
          .selectedAssessmentName
      }`
    )
  }

  if (
    resultData.value
      ?.selectedTeamName
  ) {
    parts.push(
      `Команда: ${
        resultData.value
          .selectedTeamName
      }`
    )
  }

  if (
    mentorMode.value &&
    resultData.value
      ?.selectedEmployeeName
  ) {
    parts.push(
      `Сотрудник: ${
        resultData.value
          .selectedEmployeeName
      }`
    )
  }

  if (!mentorMode.value) {
    parts.push(
      'Режим сотрудника: только ваши результаты'
    )
  }

  return parts.join(' · ')
})

const statsMessage = computed(() => {
  if (!resultData.value) {
    return mentorMode.value
      ? 'Выберите фильтры и нажмите «Показать результаты».'
      : 'Загрузка ваших результатов...'
  }

  if (mentorMode.value) {
    return (
      `Найдено попыток: ${displayedAttemptCount.value}. ` +
      `Правильных ответов: ${stats.value.right ?? 0} ` +
      `из ${stats.value.total ?? 0} ` +
      `(${stats.value.percent ?? 0}%).`
    )
  }

  if (!attempts.value.length) {
    return 'Завершённых попыток по выбранным фильтрам нет.'
  }

  if (!employeeBestAttempt.value) {
    return (
      `Найдено попыток: ${attemptCount.value}. ` +
      'Выберите конкретный ассессмент — итог будет показан по его лучшей попытке, ' +
      'а не как сумма результатов разных попыток и ассессментов.'
    )
  }

  return (
    `Лучшая попытка: №${
      employeeBestAttempt.value.attemptOrdinal ?? '—'
    }. ` +
    `Баллы: ${formatScoreNumber(employeeBestScore.value.score)} ` +
    `из ${formatScoreNumber(employeeBestScore.value.maxScore)} ` +
    `(${formatScoreNumber(employeeBestScore.value.percent)}%). ` +
    `Полностью верных ответов: ${stats.value.right ?? 0} ` +
    `из ${stats.value.total ?? 0}. ` +
    `Всего завершённых попыток по ассессменту: ${displayedAttemptCount.value}.`
  )
})

function formatScoreNumber(value) {
  const number = Number(value)

  if (!Number.isFinite(number)) {
    return '0'
  }

  return new Intl.NumberFormat(
    'ru-RU',
    {
      maximumFractionDigits: 2,
    }
  ).format(number)
}

onMounted(init)
</script>

<template>
  <ResultsPageShell
    title="Результаты ассессментов"
    :subtitle="pageSubtitle"
  >
    <template #actions>
      <UiButton
        :loading="
          loadingInitial ||
          loadingResults
        "
        loading-text="Обновление..."
        @click="init"
      >
        Обновить
      </UiButton>
    </template>

    <UiAlert
      v-if="error"
      variant="danger"
      :message="error"
    />

    <UiCard
      :title="mentorMode ? 'Фильтры' : 'Фильтр результатов'"
      :description="
        mentorMode
          ? 'Фильтры наставника применяются последовательно.'
          : 'Необязательно: сузьте список до навыка или конкретного ассессмента.'
      "
      :class="{ 'results-filter-card--employee': !mentorMode }"
    >
      <div
        class="results-filters"
        :class="{
          'results-filters--employee':
            !mentorMode,
        }"
      >
        <UiSelect
          v-model="skillId"
          label="Навык"
          :placeholder="
            mentorMode
              ? '-- выберите навык --'
              : '-- все навыки --'
          "
          :options="skills"
          :option-label="skillLabel"
          option-value="id"
          :filter="true"
          filter-placeholder="Поиск по навыкам"
          :disabled="loadingInitial"
          @change="onSkillChange"
        />

        <UiSelect
          v-if="!mentorMode"
          v-model="assessmentId"
          label="Ассессмент"
          placeholder="-- все ассессменты --"
          :options="assessments"
          :option-label="assessmentLabel"
          option-value="id"
          :disabled="
            loadingInitial ||
            loadingOptions ||
            loadingResults ||
            !assessments.length
          "
          @change="onEmployeeAssessmentChange"
        />

        <template v-if="mentorMode">
          <div class="results-filter-team">
            <h3 class="results-filter-team__title">1. Контекст ассессмента</h3>
            <div class="results-filter-team__controls">
              <UiSelect v-model="articleId" label="Статья" placeholder="-- выберите статью --" :options="articles" :option-label="articleLabel" option-value="id" :disabled="!skillId || loadingOptions" @change="onArticleChange" />
              <UiSelect v-model="assessmentId" label="Ассессмент" placeholder="-- выберите ассессмент --" :options="assessments" :option-label="assessmentLabel" option-value="id" :disabled="!articleId || loadingOptions" @change="onAssessmentChange" />
            </div>
          </div>
          <div class="results-filter-team">
            <h3 class="results-filter-team__title">2. Аудитория</h3>
            <div class="results-filter-team__controls">
              <UiSelect v-model="teamId" label="Команда" placeholder="-- выберите команду --" :options="teams" :option-label="teamLabel" option-value="id" :filter="true" filter-placeholder="Поиск по командам" :disabled="!assessmentId || loadingOptions" @change="onTeamChange" />
              <UiSelect v-model="employeeId" label="Сотрудник" placeholder="-- выберите сотрудника --" :options="employees" :option-label="employeeLabel" option-value="id" :filter="true" filter-placeholder="Поиск по сотрудникам" :disabled="!teamId || loadingOptions" />
            </div>
          </div>
        </template>

        <UiButton
          class="results-filters__submit"
          variant="primary"
          size="lg"
          :loading="loadingResults"
          :loading-text="
            mentorMode
              ? 'Загрузка результатов...'
              : 'Загрузка...'
          "
          @click="loadResults"
        >
          {{
            mentorMode
              ? 'Показать результаты'
              : 'Показать мои результаты'
          }}
        </UiButton>
      </div>
    </UiCard>

    <UiCard
      v-if="!mentorMode || resultData"
      title="Сводка"
    >
      <div
        v-if="breadcrumbs"
        class="results-breadcrumbs"
      >
        {{ breadcrumbs }}
      </div>

      <UiAlert
        variant="info"
        :message="statsMessage"
      />

      <UiStatGrid
        v-if="
          resultData &&
          (mentorMode || employeeBestAttempt)
        "
      >
        <UiStat>
          <template #label>
            {{
              mentorMode
                ? 'Попыток'
                : 'Попыток по ассессменту'
            }}
          </template>

          {{ displayedAttemptCount }}
        </UiStat>

        <UiStat>
          <template #label>Правильных</template>

          <template v-if="mentorMode">
            {{ stats.right ?? 0 }}
          </template>
          <template v-else>
            {{ stats.right ?? 0 }}
            из
            {{ stats.total ?? 0 }}
          </template>
        </UiStat>

        <UiStat>
          <template #label>
            {{
              mentorMode
                ? 'Всего ответов'
                : 'Баллы'
            }}
          </template>

          <template v-if="mentorMode">
            {{ stats.total ?? 0 }}
          </template>
          <template v-else>
            {{ formatScoreNumber(employeeBestScore.score) }}
            из
            {{ formatScoreNumber(employeeBestScore.maxScore) }}
          </template>
        </UiStat>

        <UiStat label="Процент">
          {{ formatScoreNumber(displayedPercent) }}%
        </UiStat>
      </UiStatGrid>
    </UiCard>

    <UiCard
      title="Попытки"
      :description="
        mentorMode
          ? 'Каждую попытку можно раскрыть и посмотреть ответы.'
          : 'Показаны все ваши завершённые попытки; лучшая попытка выбранного ассессмента отмечена отдельно.'
      "
    >
      <UiLoadingState
        v-if="loadingInitial"
        label="Загрузка страницы результатов..."
      />

      <UiLoadingState
        v-else-if="
          loadingResults &&
          !resultData
        "
        label="Загрузка результатов..."
      />

      <UiEmptyState
        v-else-if="
          resultData &&
          !attempts.length
        "
        :description="
          mentorMode
            ? 'По выбранным фильтрам данных не найдено.'
            : 'У вас пока нет завершённых попыток тестирования.'
        "
      />

      <div
        v-else-if="attempts.length"
        class="results-attempts"
      >
        <ResultAttemptCard
          v-for="(attempt, index) in attempts"
          :key="
            attempt.attemptId ??
            `${attempt.assessmentId}-${attempt.employeeId}-${index}`
          "
          :attempt="attempt"
          :mode="resultMode"
          :best="
            !mentorMode &&
            employeeBestAttempt &&
            String(attempt.attemptId) ===
              String(employeeBestAttempt.attemptId)
          "
          :open="
            attempts.length === 1 &&
            index === 0
          "
        />
      </div>

      <UiEmptyState
        v-else
        description="Выберите фильтры и загрузите результаты."
      />
    </UiCard>
  </ResultsPageShell>
</template>

<style scoped>
.results-filters {
  display: grid;
  grid-template-columns:
    repeat(2, minmax(0, 1fr));
  gap: 14px;
  align-items: end;
}

.results-filters--employee {
  grid-template-columns:
    repeat(2, minmax(0, 1fr));
}

.results-filters--employee .results-filters__submit {
  grid-column: 1 / -1;
  justify-self: start;
}

.results-filters__submit {
  align-self: end;
}

.results-breadcrumbs {
  margin-bottom: 12px;

  color: var(--st-text-secondary);

  font-size: 13px;
  line-height: 1.5;
}

.results-attempts {
  display: grid;
  gap: 12px;
}

@media (max-width: 900px) {
  .results-stat-grid {
    grid-template-columns:
      repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .results-filters,
  .results-filters--employee {
    grid-template-columns: 1fr;
  }

  .results-filters__submit,
  .results-filters--employee .results-filters__submit {
    width: 100%;
    grid-column: auto;
    justify-self: stretch;
  }
}

@media (max-width: 480px) {
  .results-stat-grid {
    grid-template-columns: 1fr;
  }
}

.results-filter-team { min-width: 0; padding: 12px; display: grid; gap: 10px; background: var(--st-surface-muted); border: 1px solid var(--st-border); border-radius: var(--st-radius-md); }
.results-filter-team__title { margin: 0; color: var(--st-text-secondary); font-size: var(--st-font-sm); line-height: var(--st-line-normal); }
.results-filter-team__controls { min-width: 0; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
@media (max-width: 720px) { .results-filter-team__controls { grid-template-columns: 1fr; } }

</style>
