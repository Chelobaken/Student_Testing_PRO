<script setup>
import {
  computed,
  onMounted,
  ref,
  watch,
} from 'vue'

import {
  departmentsApi,
  getApiErrorMessage,
  teamsApi,
  membershipsApi,
  skillsApi,
  mentoringApi,
} from '@/api'

import SkillsPageShell from '@/components/skills/SkillsPageShell.vue'

import {
  UiAlert,
  UiButton,
  UiEmptyState,
  UiLoadingState,
  UiSearchInput,
} from '@/components/ui'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  getSharedLearningContextCache,
  invalidateLearningContextCache,
} from '@/utils/learningContextCache'

import {
  createLatestRequestGuard,
} from '@/utils/latestRequest'

import {
  loadSkillCatalog,
  loadMentorSkillContext,
} from '@/utils/mentorSkillContext'

import {
  loadEmployeeLearningContext,
} from '@/utils/employeeLearningContext'

const authStore =
  useAuthStore()
const skillsRequest = createLatestRequestGuard()

const loading = ref(false)
const error = ref('')

const skills = ref([])
const teams = ref([])
const departments = ref([])

const filter = ref('')

const filteredSkills = computed(() => {
  const query =
    filter.value
      .trim()
      .toLowerCase()

  if (!query) {
    return skills.value
  }

  return skills.value.filter(
    (skill) =>
      String(
        skill.name ?? ''
      )
        .toLowerCase()
        .includes(query)
  )
})

const metaText = computed(() => {
  if (authStore.isAdminMode) {
    return 'Показаны все навыки, доступные администратору.'
  }

  if (authStore.isEmployeeMode) {
    if (!teams.value.length) {
      return (
        'Для текущего пользователя ' +
        'не найдена активная учебная команда.'
      )
    }

    return skills.value.length === 1
      ? 'Доступен 1 навык.'
      : `Доступно навыков: ${skills.value.length}.`
  }

  if (authStore.isMentorMode) {
    return 'Показаны навыки текущего наставника.'
  }

  return (
    'Для вашей роли доступных ' +
    'навыков не найдено.'
  )
})

function skillRoute(skill) {
  const query = {}

  if (departments.value.length === 1) {
    query.departmentId =
      departments.value[0].id
  }

  return {
    name: 'skill-details',

    params: {
      skillId: skill.id,
    },

    query,
  }
}

async function loadMentorSkills() {
  const cache = getSharedLearningContextCache(authStore)

  if (authStore.isAdminMode) {
    return loadSkillCatalog(skillsApi, cache)
  }

  if (!authStore.personId) {
    return []
  }

  const context = await loadMentorSkillContext({
    authStore,
    membershipsApi,
    skillsApi,
    cache,
  })

  return context.skills
}

async function loadEmployeeSkills() {
  return loadEmployeeLearningContext({
      personId: authStore.personId,
      membershipsApi,
      teamsApi,
      departmentsApi,
      mentoringApi,
      skillsApi,
      cache: getSharedLearningContextCache(authStore),
    })
}

async function loadSkills() {
  const requestId = skillsRequest.begin()
  const securityScope = JSON.stringify([
    authStore.sessionEpoch,
    authStore.userId,
    authStore.personId,
    authStore.activeWorkspaceRole,
  ])
  const isCurrent = () =>
    skillsRequest.isCurrent(requestId) &&
    securityScope === JSON.stringify([
      authStore.sessionEpoch,
      authStore.userId,
      authStore.personId,
      authStore.activeWorkspaceRole,
    ])

  loading.value = true
  error.value = ''

  try {
    let nextSkills = []
    let nextTeams = []
    let nextDepartments = []

    /*
     * ADMIN — отдельный глобальный контекст.
     * Даже если учётная запись дополнительно имеет EMPLOYEE/MENTOR,
     * административная страница навыков должна показывать весь список.
     */
    if (authStore.isAdminMode) {
      nextSkills = await loadMentorSkills()
    } else if (authStore.isEmployeeMode) {
      const context = await loadEmployeeSkills()
      nextSkills = context.skills
      nextTeams = context.teams
      nextDepartments = context.departments
    } else if (authStore.isMentorMode) {
      nextSkills = await loadMentorSkills()
    }

    if (!isCurrent()) return
    teams.value = nextTeams
    departments.value = nextDepartments
    skills.value =
      [...nextSkills].sort(
        (left, right) =>
          String(
            left.name ?? ''
          ).localeCompare(
            String(
              right.name ?? ''
            ),
            'ru',
            {
              sensitivity: 'base',
            }
          )
      )
  } catch (requestError) {
    if (!isCurrent()) return
    error.value =
      getApiErrorMessage(
        requestError,
        'Не удалось загрузить список навыков.'
      )
  } finally {
    if (isCurrent()) loading.value = false
  }
}

function refreshSkills() {
  invalidateLearningContextCache(authStore)
  return loadSkills()
}

watch(
  () => [
    authStore.sessionEpoch,
    authStore.personId,
    authStore.activeWorkspaceRole,
  ],
  loadSkills
)

onMounted(loadSkills)
</script>

<template>
  <SkillsPageShell
    title="Мои навыки"
    subtitle="Откройте навык, чтобы перейти к его статьям и учебным материалам."
  >
    <template #actions>
      <UiButton
        :loading="loading"
        loading-text="Обновление..."
        @click="refreshSkills"
      >
        Обновить
      </UiButton>
    </template>

    <UiAlert
      v-if="error"
      variant="danger"
      :message="error"
    />

    <section class="skills-overview">
      <div class="skills-overview__copy">
        <strong>{{ metaText }}</strong>
        <span v-if="!authStore.isEmployeeMode">
          Доступно навыков: {{ skills.length }}
        </span>
      </div>

      <UiSearchInput
        v-model="filter"
        class="skills-overview__search"
        label="Поиск"
        placeholder="Название навыка"
      />
    </section>

    <UiLoadingState
      v-if="loading && !skills.length"
      label="Загружаем навыки"
    />

    <UiEmptyState
      v-else-if="!error && !filteredSkills.length"
      title="Навыки не найдены"
      :description="
        filter.trim()
          ? 'Попробуйте изменить поисковый запрос.'
          : 'Для текущего учебного контекста доступных навыков нет.'
      "
    />

    <div v-else class="skills-grid">
      <article
        v-for="skillItem in filteredSkills"
        :key="skillItem.id"
        class="skill-tile"
      >
        <div class="skill-tile__icon" aria-hidden="true">
          <i class="pi pi-book" />
        </div>

        <div class="skill-tile__body">
          <div class="skill-tile__heading">
            <h2>
              {{ skillItem.name || 'Навык без названия' }}
            </h2>
          </div>

        </div>

        <UiButton
          variant="primary"
          :to="skillRoute(skillItem)"
        >
          Открыть навык
        </UiButton>
      </article>
    </div>
  </SkillsPageShell>
</template>

<style scoped>
.skills-overview {
  padding: 16px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(240px, 320px);
  align-items: end;
  gap: 16px;
  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
}

.skills-overview__copy {
  min-width: 0;
  display: grid;
  gap: 5px;
}

.skills-overview__copy strong {
  color: var(--st-text);
  line-height: 1.45;
}

.skills-overview__copy span {
  color: var(--st-text-secondary);
  font-size: 13px;
}

.skills-overview__search {
  min-width: 0;
}

.skills-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 280px), 1fr));
  gap: 14px;
}

.skill-tile {
  min-width: 0;
  padding: 18px;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 14px;
  align-items: start;
  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
  box-shadow: var(--st-shadow-card);
}

.skill-tile__icon {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  color: var(--st-primary-soft-text);
  background: var(--st-primary-soft);
  border-radius: 12px;
  font-size: 18px;
}

.skill-tile__body {
  min-width: 0;
  display: grid;
  gap: 8px;
}

.skill-tile__heading {
  min-width: 0;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.skill-tile h2,
.skill-tile p {
  margin: 0;
}

.skill-tile h2 {
  min-width: 0;
  color: var(--st-text);
  font-size: 17px;
  line-height: 1.3;
  overflow-wrap: anywhere;
}

.skill-tile p {
  color: var(--st-text-secondary);
  font-size: 13px;
  line-height: 1.5;
}

.skill-tile :deep(.st-ui-link-button) {
  grid-column: 1 / -1;
  justify-self: start;
}

@media (max-width: 720px) {
  .skills-overview {
    grid-template-columns: 1fr;
    align-items: stretch;
  }
}

@media (max-width: 480px) {
  .skill-tile {
    grid-template-columns: 1fr;
  }

  .skill-tile__icon {
    width: 40px;
    height: 40px;
  }

  .skill-tile :deep(.st-ui-link-button) {
    width: 100%;
    justify-content: center;
  }
}
</style>
