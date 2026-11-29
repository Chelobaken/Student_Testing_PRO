<script setup>
import {
  computed,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from 'vue'

import {
  useRoute,
} from 'vue-router'

import {
  learningApi,
  skillsApi,
} from '@/api'

import {
  presentApiError,
} from '@/utils/apiErrorPresentation'

import SkillsPageShell from '@/components/skills/SkillsPageShell.vue'

import {
  useBreadcrumbContext,
} from '@/navigation'

import {
  UiAlert,
  UiButton,
  UiCard,
  UiLoadingState,
} from '@/components/ui'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

const route = useRoute()

const authStore =
  useAuthStore()

const loading = ref(false)
const error = ref('')
const skill = ref(null)

const skillRequest =
  createAbortableRequestGuard()

const skillId = computed(() => {
  return Number(
    route.params.skillId
  )
})

useBreadcrumbContext(() => ({
  skillId: skillId.value,
  skillName:
    Number(skill.value?.id) ===
    skillId.value
      ? skill.value?.name
      : null,
}))

const pageTitle = computed(() => {
  return (
    skill.value?.name ||
    (
      skillId.value
        ? 'Навык без названия'
        : 'Карточка навыка'
    )
  )
})

const pageSubtitle = computed(() => {
  if (
    authStore.isMentorMode ||
    authStore.isAdminMode
  ) {
    return (
      'Управление статьями ' +
      'и тематикой навыка.'
    )
  }

  if (authStore.isEmployeeMode) {
    return (
      'Материалы, статьи и ассессменты по навыку.'
    )
  }

  return (
    'Краткая информация о навыке ' +
    'и доступные действия.'
  )
})

const employeeArticlesRoute =
  computed(() => ({
    name: 'skill-articles',

    params: {
      skillId:
        skillId.value,
    },

    query: {
      ...(route.query.departmentId
        ? {
            departmentId:
              route.query.departmentId,
          }
        : {}),
    },
  }))

const mentorArticlesRoute =
  computed(() => ({
    name: 'mentor-articles',

    query: {
      skillId:
        skillId.value,
    },
  }))

const mentorTopicsRoute =
  computed(() => ({
    name: 'mentor-topics',

    query: {
      skillId:
        skillId.value,
    },
  }))

async function loadSkill() {
  const {
    requestId,
    signal,
  } = skillRequest.begin()

  const requestedSkillId =
    Number(skillId.value)
  const requestedEmployeeMode =
    authStore.isEmployeeMode

  if (
    !Number.isFinite(
      requestedSkillId
    ) ||
    requestedSkillId <= 0
  ) {
    skill.value = null
    error.value =
      'Не указан корректный skillId.'
    loading.value = false

    return
  }

  loading.value = true
  error.value = ''

  try {
    const response =
      requestedEmployeeMode
        ? await learningApi.getSkill(
            requestedSkillId,
            { signal }
          )
        : await skillsApi.getById(
            requestedSkillId,
            { signal }
          )

    if (
      !skillRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    skill.value =
      response.data ?? null
  } catch (requestError) {
    if (
      !skillRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    skill.value = null

    error.value = presentApiError(
      requestError,
      {
        context: 'route-resource',
        fallback:
          'Не удалось загрузить навык.',
        notFoundMessage:
          'Навык больше не существует или недоступен.',
        forbiddenMessage:
          'Навык больше не существует или недоступен.',
      }
    ).message
  } finally {
    if (
      skillRequest.isCurrent(
        requestId
      )
    ) {
      loading.value = false
    }
  }
}

onBeforeUnmount(() => {
  skillRequest.invalidate()
})

watch(
  [
    skillId,
    () => authStore.isEmployeeMode,
  ],
  loadSkill
)

onMounted(loadSkill)
</script>

<template>
  <SkillsPageShell :title="pageTitle" :subtitle="pageSubtitle" narrow>
    <UiAlert v-if="error" variant="danger" :message="error" />

    <UiLoadingState
      v-if="loading && !skill"
      label="Загружаем навык"
    />

    <template v-else-if="skill">
      <UiCard compact>
        <div class="skill-hero">
          <div class="skill-hero__icon" aria-hidden="true"><i class="pi pi-book" /></div>
          <div class="skill-hero__copy">
            <p>{{ skill.description || 'Описание навыка пока не заполнено.' }}</p>
          </div>
        </div>
      </UiCard>

      <section class="skill-destinations">
        <article class="skill-destination">
          <div>
            <span class="skill-destination__eyebrow">Продолжить обучение</span>
            <h2>Статьи</h2>
            <p>Откройте статьи, материалы и доступные ассессменты по этому навыку.</p>
          </div>
          <UiButton
            variant="primary"
            :to="authStore.isMentorMode || authStore.isAdminMode ? mentorArticlesRoute : employeeArticlesRoute"
          >
            Открыть статьи
          </UiButton>
        </article>

        <article
          v-if="authStore.isMentorMode || authStore.isAdminMode"
          class="skill-destination"
        >
          <div>
            <span class="skill-destination__eyebrow">Структура навыка</span>
            <h2>Тематики</h2>
            <p>Управление тематикой, к которой привязываются вопросы и учебный контент.</p>
          </div>
          <UiButton :to="mentorTopicsRoute">Открыть тематики</UiButton>
        </article>
      </section>
    </template>
  </SkillsPageShell>
</template>

<style scoped>
.skill-hero {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.skill-hero__icon {
  width: 52px;
  height: 52px;
  display: grid;
  place-items: center;
  color: var(--st-primary-soft-text);
  background: var(--st-primary-soft);
  border-radius: 14px;
  font-size: 21px;
}

.skill-hero__copy {
  min-width: 0;
  display: grid;
  gap: 10px;
}

.skill-hero__meta { display: flex; flex-wrap: wrap; gap: 8px; }
.skill-hero p { margin: 0; color: var(--st-text-secondary); line-height: 1.65; overflow-wrap: anywhere; }

.skill-destinations {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 280px), 1fr));
  gap: 14px;
}

.skill-destination {
  min-width: 0;
  padding: 18px;
  display: grid;
  align-content: space-between;
  gap: 18px;
  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
  box-shadow: var(--st-shadow-card);
}

.skill-destination__eyebrow { color: var(--st-text-muted); font-size: 12px; font-weight: var(--st-font-weight-bold); text-transform: uppercase; letter-spacing: .04em; }
.skill-destination h2 { margin: 5px 0 0; color: var(--st-text); font-size: 19px; }
.skill-destination p { margin: 8px 0 0; color: var(--st-text-secondary); font-size: 13px; line-height: 1.55; }
.skill-destination :deep(.st-ui-link-button) { justify-self: start; }

@media (max-width: 480px) {
  .skill-hero { grid-template-columns: 1fr; }
  .skill-destination :deep(.st-ui-link-button) { width: 100%; justify-content: center; }
}
</style>
