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
  getApiErrorMessage,
  learningApi,
} from '@/api'

import ArticlesPageShell from '@/components/articles/ArticlesPageShell.vue'

import {
  useBreadcrumbContext,
} from '@/navigation'

import {
  UiAlert,
  UiButton,
  UiEmptyState,
  UiLoadingState,
  UiTag,
} from '@/components/ui'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

const route = useRoute()

const skill = ref(null)
const articles = ref([])

const loading = ref(false)
const error = ref('')

const articlesRequest =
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
  if (skill.value?.name) {
    return (
      `Статьи: ` +
      skill.value.name
    )
  }

  return 'Статьи'
})

const pageSubtitle = computed(() => {
  if (!skill.value) {
    return (
      'Доступные статьи навыка.'
    )
  }

  const skillName =
    skill.value.name ||
    'Навык без названия'

  return (
    `${skillName}. ` +
    `Статей: ${articles.value.length}`
  )
})

function articleRoute(article) {
  return {
    name: 'article-details',

    params: {
      articleId: article.id,
    },

    query: {
      skillId:
        skillId.value,

      ...(route.query.departmentId
        ? {
            departmentId:
              route.query.departmentId,
          }
        : {}),
    },
  }
}

async function loadArticles() {
  const {
    requestId,
    signal,
  } = articlesRequest.begin()

  const requestedSkillId =
    Number(skillId.value)

  if (
    !Number.isFinite(
      requestedSkillId
    ) ||
    requestedSkillId <= 0
  ) {
    error.value =
      'Не указан корректный skillId.'

    skill.value = null
    articles.value = []
    loading.value = false

    return
  }

  loading.value = true
  error.value = ''

  try {
    const [
      skillResponse,
      articlesResponse,
    ] = await Promise.all([
      learningApi.getSkill(
        requestedSkillId,
        { signal }
      ),

      learningApi
        .getSkillArticles(
          requestedSkillId,
          { signal }
        ),
    ])

    if (
      !articlesRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    skill.value =
      skillResponse.data ?? null

    articles.value =
      listFromResponse(
        articlesResponse
      )
  } catch (requestError) {
    if (
      !articlesRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    skill.value = null
    articles.value = []

    error.value =
      getApiErrorMessage(
        requestError,
        'Не удалось загрузить список статей.'
      )
  } finally {
    if (
      articlesRequest.isCurrent(
        requestId
      )
    ) {
      loading.value = false
    }
  }
}

onBeforeUnmount(() => {
  articlesRequest.invalidate()
})

watch(
  skillId,
  loadArticles
)

onMounted(loadArticles)
</script>

<template>
  <ArticlesPageShell :title="pageTitle" :subtitle="pageSubtitle">
    <template #actions>
      <UiButton :loading="loading" loading-text="Обновление..." @click="loadArticles">
        Обновить
      </UiButton>
    </template>

    <UiAlert v-if="error" variant="danger" :message="error" />

    <UiLoadingState
      v-if="loading && !articles.length"
      label="Загружаем статьи"
    />

    <UiEmptyState
      v-else-if="!error && !articles.length"
      title="Статей пока нет"
      description="Для этого навыка ещё не опубликованы доступные статьи."
    />

    <div v-else class="articles-grid">
      <article v-for="article in articles" :key="article.id" class="article-tile">
        <div class="article-tile__top">
          <div class="article-tile__ordinal">{{ article.ordinal ?? '—' }}</div>
          <div class="article-tile__copy">
            <h2>{{ article.title || 'Статья без названия' }}</h2>
            <div class="article-tile__meta">
              <UiTag v-if="article.courseName" :value="article.courseName" />
              <UiTag
                v-if="article.versionNumber != null"
                variant="info"
                :value="`Версия ${article.versionNumber}`"
              />
            </div>
          </div>
        </div>

        <UiButton variant="primary" :to="articleRoute(article)">
          Открыть статью
        </UiButton>
      </article>
    </div>
  </ArticlesPageShell>
</template>

<style scoped>
.articles-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr));
  gap: 14px;
}

.article-tile {
  min-width: 0;
  padding: 18px;
  display: grid;
  align-content: space-between;
  gap: 20px;
  background: var(--st-surface);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
  box-shadow: var(--st-shadow-card);
}

.article-tile__top {
  min-width: 0;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 13px;
  align-items: start;
}

.article-tile__ordinal {
  min-width: 44px;
  height: 44px;
  padding: 0 10px;
  display: grid;
  place-items: center;
  color: var(--st-primary-soft-text);
  background: var(--st-primary-soft);
  border-radius: 12px;
  font-weight: var(--st-font-weight-bold);
}

.article-tile__copy { min-width: 0; display: grid; gap: 10px; }
.article-tile h2 { margin: 0; color: var(--st-text); font-size: 17px; line-height: 1.35; overflow-wrap: anywhere; }
.article-tile__meta { display: flex; flex-wrap: wrap; gap: 6px; }
.article-tile :deep(.st-ui-link-button) { justify-self: start; }

@media (max-width: 480px) {
  .article-tile :deep(.st-ui-link-button) { width: 100%; justify-content: center; }
}
</style>
