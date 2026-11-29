package org.santayn.skillcheck.mobile.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import org.santayn.skillcheck.mobile.data.model.ArticleAssignmentDto

/** Правила видимости статей сотрудникам — как в PublicLearningRestController.accessibleArticlesForSkill. */
class CourseAccessTests {
    private val now = Instant.parse("2026-10-11T12:00:00Z")

    private fun assignment(
        status: Int = 1,
        from: String? = null,
        closed: String? = null,
    ) = ArticleAssignmentDto(id = 1, mentoringAssignmentId = 10, courseArticleId = 5, availableFromUtc = from, closedAtUtc = closed, status = status)

    @Test
    fun explicitArticleAssignmentsWinOverCourseVersion() {
        val source = employeeArticleSource(courseVersionId = 3, articleAssignments = listOf(assignment()), versionArticleCount = 0, now = now)
        assertEquals(EmployeeArticleSource.Assigned(1), source)
        assertFalse(source.hidesAllArticles)
    }

    @Test
    fun emptyCourseVersionHidesAllArticles() {
        val source = employeeArticleSource(courseVersionId = 3, articleAssignments = emptyList(), versionArticleCount = 0, now = now)
        assertEquals(EmployeeArticleSource.CourseVersion(0), source)
        assertTrue(source.hidesAllArticles)
    }

    @Test
    fun courseVersionWithArticlesOrUnknownCountIsNotFlagged() {
        assertFalse(employeeArticleSource(3, emptyList(), versionArticleCount = 4, now = now).hidesAllArticles)
        assertFalse(employeeArticleSource(3, emptyList(), versionArticleCount = null, now = now).hidesAllArticles)
    }

    @Test
    fun withoutVersionEmployeesSeeSkillArticles() {
        assertEquals(EmployeeArticleSource.Skill, employeeArticleSource(null, emptyList(), null, now))
    }

    @Test
    fun inactiveOrClosedOrFutureArticleAssignmentsAreIgnored() {
        val ignored = listOf(
            assignment(status = 2),
            assignment(closed = "2026-10-01T00:00:00Z"),
            assignment(from = "2026-12-01T00:00:00Z"),
        )
        ignored.forEach { assertFalse(it.isActiveAt(now), "$it") }
        assertEquals(EmployeeArticleSource.CourseVersion(0), employeeArticleSource(3, ignored, 0, now))
        assertTrue(assignment(from = "2026-10-01T00:00:00Z", closed = "2026-12-01T00:00:00Z").isActiveAt(now))
    }
}
