package org.santayn.skillcheck.mobile.domain

import kotlin.time.Instant
import org.santayn.skillcheck.mobile.core.util.parseInstantOrNull
import org.santayn.skillcheck.mobile.data.model.ArticleAssignmentDto

/*
 * Какие статьи видят сотрудники команды по нагрузке наставников — повторяет PublicLearningRestController
 * (accessibleArticlesForSkill): правила проверяются по порядку, срабатывает первое.
 *  1. У нагрузки есть активные назначения статей (ArticleAssignment) — только они.
 *  2. У нагрузки выбрана версия курса — только статьи этой версии.
 *  3. Иначе — статьи навыка наставника (по skillMembershipId).
 */

/** Откуда берутся статьи сотрудников команды. */
sealed interface EmployeeArticleSource {
    /** Отдельно назначенные статьи (правило 1). */
    data class Assigned(val count: Int) : EmployeeArticleSource

    /** Статьи версии курса (правило 2); [count] null — число не удалось узнать. */
    data class CourseVersion(val count: Int?) : EmployeeArticleSource

    /** Статьи навыка наставника (правило 3). */
    data object Skill : EmployeeArticleSource
}

/** Назначение статьи действует сейчас (статус «активно», период доступности начался и не закрыт). */
fun ArticleAssignmentDto.isActiveAt(now: Instant): Boolean {
    if (status != ARTICLE_ASSIGNMENT_ACTIVE) return false
    val from = parseInstantOrNull(availableFromUtc)
    val closed = parseInstantOrNull(closedAtUtc)
    return (from == null || now >= from) && (closed == null || now < closed)
}

fun employeeArticleSource(
    courseVersionId: Int?,
    articleAssignments: List<ArticleAssignmentDto>,
    versionArticleCount: Int?,
    now: Instant,
): EmployeeArticleSource {
    val active = articleAssignments.count { it.isActiveAt(now) }
    return when {
        active > 0 -> EmployeeArticleSource.Assigned(active)
        courseVersionId != null -> EmployeeArticleSource.CourseVersion(versionArticleCount)
        else -> EmployeeArticleSource.Skill
    }
}

/** Сотрудники команды не увидят ни одной статьи: выбрана пустая версия курса и нет отдельно назначенных статей. */
val EmployeeArticleSource.hidesAllArticles: Boolean
    get() = this is EmployeeArticleSource.CourseVersion && count == 0

private const val ARTICLE_ASSIGNMENT_ACTIVE = 1
