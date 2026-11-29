/*
 * Какие статьи видят сотрудники команды по нагрузке наставников — повторяет
 * PublicLearningRestController.accessibleArticlesForSkill: правила проверяются
 * по порядку, срабатывает первое.
 *  1. У нагрузки есть активные назначения статей (ArticleAssignment) — только они.
 *  2. У нагрузки выбрана версия курса — только статьи этой версии.
 *  3. Иначе — статьи навыка наставника (по skillMembershipId).
 */

const ARTICLE_ASSIGNMENT_ACTIVE = 1

function parseInstant(value) {
  if (!value) {
    return null
  }

  const time = Date.parse(value)
  return Number.isNaN(time) ? null : time
}

/** Назначение статьи действует сейчас: статус «активно», период начался и не закрыт. */
export function isArticleAssignmentActive(item, now = Date.now()) {
  if (Number(item?.status) !== ARTICLE_ASSIGNMENT_ACTIVE) {
    return false
  }

  const from = parseInstant(item.availableFromUtc)
  const closed = parseInstant(item.closedAtUtc)

  return (from === null || now >= from) && (closed === null || now < closed)
}

/**
 * Откуда берутся статьи сотрудников команды:
 * { kind: 'assigned', count } | { kind: 'version', count } | { kind: 'skill' }.
 * count у версии — null, если число статей неизвестно.
 */
export function employeeArticleSource({
  courseVersionId,
  articleAssignments = [],
  versionArticleCount = null,
  now = Date.now(),
}) {
  const active = articleAssignments.filter((item) => isArticleAssignmentActive(item, now)).length

  if (active > 0) {
    return { kind: 'assigned', count: active }
  }

  if (courseVersionId) {
    return { kind: 'version', count: versionArticleCount }
  }

  return { kind: 'skill' }
}

/** Сотрудники команды не увидят ни одной статьи: выдана пустая версия и отдельных статей нет. */
export function hidesAllArticles(source) {
  return source?.kind === 'version' && source.count === 0
}

/** Подпись версии для списков: «Шаблон · vN». */
export function courseVersionLabel(version, templateName = '') {
  const number = `v${version?.versionNumber ?? '?'}`
  return templateName ? `${templateName} · ${number}` : number
}

/** Пояснение к версии в выпадающем списке: название и статус публикации. */
export function courseVersionDescription(version) {
  const status = version?.published ? 'опубликована' : 'черновик'
  return [version?.title, status].filter(Boolean).join(' · ')
}
