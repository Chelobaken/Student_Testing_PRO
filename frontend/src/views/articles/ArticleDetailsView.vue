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

import {
  presentApiError,
} from '@/utils/apiErrorPresentation'

import ArticleMarkdown from '@/components/articles/ArticleMarkdown.vue'
import { saveBlobResponse } from '@/utils/fileDownload'
import { markdownPlainText } from '@/utils/markdown'
import { useSpeech } from '@/composables/shared/useSpeech'
import ArticlesPageShell from '@/components/articles/ArticlesPageShell.vue'

import {
  useBreadcrumbContext,
} from '@/navigation'

import {
  UiAlert,
  UiButton,
  UiCard,
  UiEmptyState,
  UiLoadingState,
  UiTag,
} from '@/components/ui'

import {
  useAuthStore,
} from '@/stores/auth'

import {
  listFromResponse,
} from '@/utils/apiData'

import {
  createAbortableRequestGuard,
} from '@/utils/latestRequest'

const route = useRoute()
const authStore = useAuthStore()

const article = ref(null)
const materials = ref([])
const assessments = ref([])

const loading = ref(false)
const error = ref('')

const articleRequest =
  createAbortableRequestGuard()

const downloadingMaterialId =
  ref(null)

const canTakeAssessments = computed(() => {
  return authStore.isEmployeeMode
})

const articleId = computed(() => {
  return Number(
    route.params.articleId
  )
})

const skillId = computed(() => {
  const value =
    Number(
      route.query.skillId
    )

  return (
    Number.isFinite(value) &&
    value > 0
  )
    ? value
    : null
})

useBreadcrumbContext(() => {
  const current = article.value
  const currentArticleId =
    articleId.value

  const matchesCurrentArticle =
    Number(current?.id) ===
    currentArticleId

  const loadedSkillId =
    matchesCurrentArticle
      ? Number(current?.skillId)
      : null

  return {
    articleId: currentArticleId,
    articleTitle:
      matchesCurrentArticle
        ? current?.title
        : null,
    skillId:
      Number.isFinite(
        loadedSkillId
      ) && loadedSkillId > 0
        ? loadedSkillId
        : skillId.value,
  }
})

const pageTitle = computed(() => {
  return (
    article.value?.title ||
    (
      articleId.value
        ? 'Статья без названия'
        : 'Статья'
    )
  )
})

const articleMeta = computed(() => {
  const current =
    article.value

  if (!current) {
    return (
      'Материалы и ассессменты статьи.'
    )
  }

  const parts = []

  if (current.courseName) {
    parts.push(
      current.courseName
    )
  }

  if (
    Number(
      current.versionNumber
    ) > 0
  ) {
    parts.push(
      `версия ${current.versionNumber}`
    )
  }

  if (
    current.ordinal !==
      null &&
    current.ordinal !==
      undefined
  ) {
    parts.push(
      `статья ${current.ordinal}`
    )
  }

  return (
    parts.join(', ') ||
    'Материалы и ассессменты статьи.'
  )
})

function validPositiveId(value) {
  const id = Number(value)

  return (
    Number.isInteger(id) &&
    id > 0
  )
    ? id
    : null
}

function attemptsText(assessment) {
  const allowed =
    Number(assessment.attemptsAllowed) ||
    0

  if (!assessment.attemptsChecked) {
    return `— / ${allowed}`
  }

  return (
    `${assessment.attemptsUsed} / ${allowed}` +
    ` · осталось ${assessment.attemptsLeft}`
  )
}

function assessmentStatusTitle(assessment) {
  if (!canTakeAssessments.value) {
    return 'Недоступен для роли'
  }

  if (!assessment.available) {
    return 'Недоступен'
  }

  if (assessment.availabilityCheckFailed) {
    return 'Проверка недоступна'
  }

  if (assessment.canResume) {
    return 'Можно продолжить'
  }

  if (assessment.canStartNew) {
    return 'Доступен'
  }

  if (assessment.attemptsChecked && assessment.attemptsLeft <= 0) {
    return 'Попытки закончились'
  }

  return 'Недоступен'
}

function assessmentStatusDescription(assessment) {
  if (!canTakeAssessments.value) {
    return 'Для текущей роли прохождение ассессментов недоступно.'
  }

  if (!assessment.available) {
    return (
      assessment.statusMessage ||
      'Ассессмент сейчас недоступен.'
    )
  }

  if (
    assessment.assignmentId === null ||
    assessment.assignmentId === undefined
  ) {
    return 'Для ассессмента отсутствует доступное назначение.'
  }

  if (assessment.availabilityCheckFailed) {
    return (
      'Не удалось проверить использованные попытки. ' +
      'Запуск временно заблокирован.'
    )
  }

  if (assessment.canResume) {
    return (
      'Есть незавершённая попытка. ' +
      `Осталось новых: ${assessment.attemptsLeft}.`
    )
  }

  if (assessment.attemptsChecked && assessment.attemptsLeft <= 0) {
    return 'Доступные попытки закончились.'
  }

  if (assessment.canStartNew) {
    return `Осталось попыток: ${assessment.attemptsLeft}.`
  }

  return 'Ассессмент сейчас недоступен.'
}

function assessmentStatusVariant(assessment) {
  if (assessment.canResume || assessment.canStartNew) {
    return 'success'
  }

  if (assessment.availabilityCheckFailed) {
    return 'warning'
  }

  if (assessment.attemptsChecked && assessment.attemptsLeft <= 0) {
    return 'danger'
  }

  return 'secondary'
}

function withClientAvailability(source) {
  if (!Array.isArray(source)) {
    return []
  }

  return source.map((assessment) => {
      const assignmentId =
        validPositiveId(
          assessment.assignmentId
        )

      const attemptsAllowed =
        Math.max(
          0,
          Number(
            assessment.attemptsAllowed
          ) || 0
        )

      const attemptsLeft =
        Math.max(
          0,
          Number(
            assessment.attemptsRemaining
          ) || 0
        )

      const attemptsUsed =
        Math.max(
          0,
          attemptsAllowed -
            attemptsLeft
        )

      const canResume =
        Boolean(
          assessment.available &&
          assessment.canResume
        )

      const base = {
        ...assessment,
        attemptsChecked: true,
        attemptsUsed,
        attemptsLeft,
        canResume,
        canStartNew:
          Boolean(
            assessment.available &&
            !canResume &&
            attemptsLeft > 0
          ),
        availabilityCheckFailed: false,
      }

      /*
       * MENTOR не имеет assessments.take в текущей ролевой модели.
       * USER вообще не должен попадать на article route.
       */
      if (!canTakeAssessments.value) {
        return {
          ...base,
          canResume: false,
          canStartNew: false,
        }
      }

      if (!assessment.available || !assignmentId) {
        return {
          ...base,
          canResume: false,
          canStartNew: false,
        }
      }

      return base
    })
}

function assessmentRoute(assessment) {
  const query = {}

  if (
    assessment.assignmentId !==
      null &&
    assessment.assignmentId !==
      undefined
  ) {
    query.assignmentId =
      assessment.assignmentId
  }

  if (skillId.value) {
    query.skillId =
      skillId.value
  }

  if (articleId.value) {
    query.articleId =
      articleId.value
  }

  if (route.query.departmentId) {
    query.departmentId =
      route.query.departmentId
  }

  return {
    name: 'assessment',

    params: {
      assessmentId: assessment.id,
    },

    query,
  }
}

function responseFilename(
  response,
  fallback
) {
  const disposition =
    response.headers?.[
      'content-disposition'
    ]

  if (!disposition) {
    return fallback
  }

  const encodedMatch =
    disposition.match(
      /filename\*=UTF-8''([^;]+)/i
    )

  if (encodedMatch?.[1]) {
    try {
      return decodeURIComponent(
        encodedMatch[1]
      )
    } catch {
      return encodedMatch[1]
    }
  }

  const simpleMatch =
    disposition.match(
      /filename="?([^";]+)"?/i
    )

  return (
    simpleMatch?.[1] ||
    fallback
  )
}

const exportingFormat = ref('')

const speech = useSpeech()
const speakingBody = computed(() => speech.speakingKey.value === 'article-body')

function toggleBodySpeech() {
  speech.toggle('article-body', markdownPlainText(article.value?.body ?? ''))
}

/** Текст статьи файлом PDF или Word. */
async function exportArticleText(format) {
  if (exportingFormat.value) {
    return
  }

  exportingFormat.value = format
  error.value = ''

  try {
    const response = await learningApi.exportArticleText(articleId.value, format)
    saveBlobResponse(response, `article.${format}`)
  } catch (requestError) {
    error.value = getApiErrorMessage(requestError, 'Не удалось скачать текст статьи.')
  } finally {
    exportingFormat.value = ''
  }
}

async function downloadMaterial(
  material
) {
  if (
    downloadingMaterialId.value
  ) {
    return
  }

  downloadingMaterialId.value =
    material.id

  error.value = ''

  try {
    const response =
      await learningApi
        .downloadMaterial(
          articleId.value,
          material.id
        )

    const blob =
      response.data instanceof Blob
        ? response.data
        : new Blob(
            [response.data],
            {
              type:
                material.contentType ||
                undefined,
            }
          )

    const url =
      URL.createObjectURL(
        blob
      )

    const link =
      document.createElement(
        'a'
      )

    link.href = url

    link.download =
      responseFilename(
        response,
        material.fileName ||
          'article-material'
      )

    document.body.appendChild(
      link
    )

    link.click()
    link.remove()

    URL.revokeObjectURL(url)
  } catch (requestError) {
    error.value =
      getApiErrorMessage(
        requestError,
        'Не удалось скачать материал статьи.'
      )
  } finally {
    downloadingMaterialId.value =
      null
  }
}

async function loadArticle() {
  const {
    requestId,
    signal,
  } = articleRequest.begin()

  const requestedArticleId =
    Number(articleId.value)

  if (
    !Number.isFinite(
      requestedArticleId
    ) ||
    requestedArticleId <= 0
  ) {
    error.value =
      'Не указан корректный articleId.'

    article.value = null
    materials.value = []
    assessments.value = []
    loading.value = false

    return
  }

  loading.value = true
  error.value = ''

  try {
    const [
      articleResponse,
      materialsResponse,
      assessmentsResponse,
    ] = await Promise.all([
      learningApi.getArticle(
        requestedArticleId,
        { signal }
      ),

      learningApi
        .getArticleMaterials(
          requestedArticleId,
          { signal }
        ),

      learningApi.getArticleAssessments(
        requestedArticleId,
        { signal }
      ),
    ])

    if (
      !articleRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    article.value =
      articleResponse.data ?? null

    materials.value =
      listFromResponse(
        materialsResponse
      )

    assessments.value =
      withClientAvailability(
        listFromResponse(
          assessmentsResponse
        )
      )
  } catch (requestError) {
    if (
      !articleRequest.isCurrent(
        requestId
      )
    ) {
      return
    }

    article.value = null
    materials.value = []
    assessments.value = []

    error.value = presentApiError(
      requestError,
      {
        context: 'route-resource',
        fallback:
          'Не удалось загрузить данные статьи.',
        notFoundMessage:
          'Статья больше не существует или недоступна.',
        forbiddenMessage:
          'Статья больше не существует или недоступна.',
      }
    ).message
  } finally {
    if (
      articleRequest.isCurrent(
        requestId
      )
    ) {
      loading.value = false
    }
  }
}

onBeforeUnmount(() => {
  articleRequest.invalidate()
})

watch(
  articleId,
  loadArticle
)

onMounted(loadArticle)
</script>

<template>
  <ArticlesPageShell :title="pageTitle" :subtitle="articleMeta" narrow>
    <template #actions>
      <UiButton variant="secondary" :loading="loading" loading-text="Обновление..." @click="loadArticle">
        Обновить
      </UiButton>
    </template>

    <UiAlert v-if="error" variant="danger" :message="error" />

    <UiLoadingState
      v-if="loading && !article"
      label="Загружаем статью"
    />

    <template v-else-if="article">
      <UiCard compact>
        <div class="article-overview">
          <div class="article-overview__description">
            <span class="article-overview__eyebrow">О статье</span>
            <p>{{ article.description || 'Описание статьи пока не заполнено.' }}</p>
          </div>

          <div class="article-overview__meta">
            <UiTag v-if="article.courseName" :value="article.courseName" />
            <UiTag
              v-if="!authStore.isEmployeeMode && article.versionNumber != null"
              variant="info"
              :value="`Версия ${article.versionNumber}`"
            />
            <UiTag
              v-if="article.ordinal != null"
              :value="`Статья ${article.ordinal}`"
            />
          </div>
        </div>
      </UiCard>

      <UiCard
        v-if="article.body"
        title="Текст статьи"
      >
        <template #actions>
          <UiButton
            v-if="speech.supported"
            variant="secondary"
            size="sm"
            :icon="speakingBody ? 'pi pi-stop-circle' : 'pi pi-volume-up'"
            :label="speakingBody ? 'Остановить чтение' : 'Прочитать вслух'"
            :aria-pressed="speakingBody ? 'true' : 'false'"
            @click="toggleBodySpeech"
          />
          <UiButton
            v-for="format in ['pdf', 'docx']"
            :key="format"
            variant="secondary"
            size="sm"
            icon="pi pi-download"
            :label="format.toUpperCase()"
            :loading="exportingFormat === format"
            :disabled="Boolean(exportingFormat)"
            @click="exportArticleText(format)"
          />
        </template>
        <UiAlert
          v-if="speech.problem.value"
          variant="warning"
          :message="speech.problem.value"
          closable
          @close="speech.problem.value = ''"
        />
        <ArticleMarkdown :source="article.body" />
      </UiCard>

      <UiCard
        title="Материалы"
        :description="materials.length ? `Файлов: ${materials.length}` : 'Прикреплённые материалы статьи'"
      >
        <UiEmptyState
          v-if="!materials.length"
          compact
          description="Для этой статьи пока нет прикреплённых материалов."
        />

        <div v-else class="article-materials">
          <article v-for="material in materials" :key="material.id" class="article-material">
            <div class="article-material__icon" aria-hidden="true"><i class="pi pi-file" /></div>
            <div class="article-material__copy">
              <strong>{{ material.fileName || 'Материал без названия' }}</strong>
              <UiTag :value="material.contentType || 'Файл'" />
            </div>
            <UiButton
              size="sm"
              :loading="downloadingMaterialId === material.id"
              loading-text="Скачивание..."
              @click="downloadMaterial(material)"
            >
              Скачать
            </UiButton>
          </article>
        </div>
      </UiCard>

      <UiCard
        title="Ассессменты"
        :description="assessments.length ? `Доступно ассессментов: ${assessments.length}` : 'Опубликованные ассессменты статьи'"
      >
        <UiEmptyState
          v-if="!assessments.length"
          compact
          description="Для этой статьи пока нет опубликованных ассессментов."
        />

        <div v-else class="article-assessments">
          <article v-for="assessmentItem in assessments" :key="assessmentItem.id" class="article-assessment-card">
            <div class="article-assessment-card__header">
              <div class="article-assessment-card__copy">
                <h3>{{ assessmentItem.title || 'Ассессмент без названия' }}</h3>
                <p v-if="assessmentItem.description">{{ assessmentItem.description }}</p>
              </div>
              <UiTag
                :variant="assessmentStatusVariant(assessmentItem)"
                :value="assessmentStatusTitle(assessmentItem)"
              />
            </div>

            <div class="article-assessment-card__meta">
              <span><strong>{{ assessmentItem.questionCount ?? '—' }}</strong> вопросов</span>
              <span><strong>{{ attemptsText(assessmentItem) }}</strong></span>
            </div>

            <p class="article-assessment-card__status">{{ assessmentStatusDescription(assessmentItem) }}</p>

            <UiButton
              v-if="assessmentItem.canResume || assessmentItem.canStartNew"
              variant="primary"
              :to="assessmentRoute(assessmentItem)"
            >
              {{ assessmentItem.canResume ? 'Продолжить ассессмент' : 'Пройти ассессмент' }}
            </UiButton>

          </article>
        </div>
      </UiCard>
    </template>
  </ArticlesPageShell>
</template>

<style scoped>
.article-overview { display: grid; gap: 14px; }
.article-overview__description { min-width: 0; display: grid; gap: 7px; }
.article-overview__eyebrow { color: var(--st-text-muted); font-size: 12px; font-weight: var(--st-font-weight-bold); text-transform: uppercase; letter-spacing: .04em; }
.article-overview p { margin: 0; color: var(--st-text-secondary); line-height: 1.65; overflow-wrap: anywhere; }
.article-overview__meta { display: flex; flex-wrap: wrap; gap: 7px; }

.article-materials { display: grid; gap: 10px; }
.article-material {
  min-width: 0;
  padding: 12px;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-control);
}
.article-material__icon { width: 40px; height: 40px; display: grid; place-items: center; color: var(--st-primary-soft-text); background: var(--st-primary-soft); border-radius: 10px; }
.article-material__copy { min-width: 0; display: grid; justify-items: start; gap: 7px; }
.article-material__copy strong { max-width: 100%; color: var(--st-text); overflow-wrap: anywhere; }

.article-assessments { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 310px), 1fr)); gap: 12px; }
.article-assessment-card {
  min-width: 0;
  padding: 16px;
  display: grid;
  align-content: start;
  gap: 14px;
  background: var(--st-surface-muted);
  border: 1px solid var(--st-border);
  border-radius: var(--st-radius-card);
}
.article-assessment-card__header { min-width: 0; display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
.article-assessment-card__copy { min-width: 0; display: grid; gap: 6px; }
.article-assessment-card h3, .article-assessment-card p { margin: 0; }
.article-assessment-card h3 { color: var(--st-text); font-size: 16px; line-height: 1.35; overflow-wrap: anywhere; }
.article-assessment-card__copy p, .article-assessment-card__status { color: var(--st-text-secondary); font-size: 13px; line-height: 1.5; overflow-wrap: anywhere; }
.article-assessment-card__meta { display: flex; flex-wrap: wrap; gap: 8px 14px; color: var(--st-text-secondary); font-size: 12px; }
.article-assessment-card__meta strong { color: var(--st-text); }
.article-assessment-card :deep(.st-ui-link-button), .article-assessment-card :deep(.st-ui-button) { justify-self: start; }

@media (max-width: 560px) {
  .article-material { grid-template-columns: auto minmax(0, 1fr); }
  .article-material :deep(.st-ui-button) { grid-column: 1 / -1; width: 100%; }
  .article-assessment-card__header { flex-direction: column; }
  .article-assessment-card :deep(.st-ui-link-button), .article-assessment-card :deep(.st-ui-button) { width: 100%; justify-content: center; }
}
</style>
