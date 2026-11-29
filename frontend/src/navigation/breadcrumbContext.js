import {
  inject,
  provide,
  reactive,
  toValue,
  watchEffect,
} from 'vue'

export const BREADCRUMB_CONTEXT_KEY = Symbol(
  'breadcrumb-context'
)

function positiveId(value) {
  const id = Number(value)

  return Number.isFinite(id) && id > 0
    ? id
    : null
}

function nonEmptyText(value) {
  if (typeof value !== 'string') {
    return null
  }

  const text = value.trim()

  return text || null
}

function routeEntityId(route, key) {
  return positiveId(
    route?.params?.[key] ??
      route?.query?.[key]
  )
}

export function createBreadcrumbContextStore() {
  const skills = reactive({})
  const articles = reactive({})
  const assessments = reactive({})

  function remember(context = {}) {
    const skillId = positiveId(
      context.skillId
    )
    const articleId = positiveId(
      context.articleId
    )
    const assessmentId = positiveId(
      context.assessmentId
    )

    const skillName = nonEmptyText(
      context.skillName
    )
    const articleTitle = nonEmptyText(
      context.articleTitle
    )
    const assessmentTitle = nonEmptyText(
      context.assessmentTitle
    )

    if (skillId) {
      skills[skillId] = {
        ...(skills[skillId] ?? {}),
        ...(skillName
          ? { name: skillName }
          : {}),
      }
    }

    if (articleId) {
      articles[articleId] = {
        ...(articles[articleId] ?? {}),
        ...(articleTitle
          ? { title: articleTitle }
          : {}),
        ...(skillId
          ? { skillId }
          : {}),
      }
    }

    if (assessmentId) {
      assessments[assessmentId] = {
        ...(assessments[assessmentId] ?? {}),
        ...(assessmentTitle
          ? { title: assessmentTitle }
          : {}),
        ...(articleId
          ? { articleId }
          : {}),
        ...(skillId
          ? { skillId }
          : {}),
      }
    }
  }

  function contextForRoute(route) {
    const assessmentId =
      routeEntityId(route, 'assessmentId')

    const assessmentContext = assessmentId
      ? assessments[assessmentId]
      : null

    const articleId =
      routeEntityId(route, 'articleId') ??
      positiveId(assessmentContext?.articleId)

    const articleContext = articleId
      ? articles[articleId]
      : null

    const skillId =
      routeEntityId(route, 'skillId') ??
      positiveId(assessmentContext?.skillId) ??
      positiveId(articleContext?.skillId)

    const skillContext = skillId
      ? skills[skillId]
      : null

    return {
      ...(skillId
        ? { skillId }
        : {}),
      ...(skillContext?.name
        ? {
            skillName:
              skillContext.name,
          }
        : {}),
      ...(articleId
        ? { articleId }
        : {}),
      ...(articleContext?.title
        ? {
            articleTitle:
              articleContext.title,
          }
        : {}),
      ...(assessmentId
        ? { assessmentId }
        : {}),
      ...(assessmentContext?.title
        ? {
            assessmentTitle:
              assessmentContext.title,
          }
        : {}),
    }
  }

  return {
    remember,
    contextForRoute,
  }
}

export function provideBreadcrumbContext() {
  const store =
    createBreadcrumbContextStore()

  provide(
    BREADCRUMB_CONTEXT_KEY,
    store
  )

  return store
}

export function useBreadcrumbContextStore() {
  return inject(
    BREADCRUMB_CONTEXT_KEY,
    null
  )
}

export function useBreadcrumbContext(source) {
  const store =
    useBreadcrumbContextStore()

  if (!store) {
    return null
  }

  watchEffect(() => {
    store.remember(
      toValue(source) ?? {}
    )
  })

  return store
}
