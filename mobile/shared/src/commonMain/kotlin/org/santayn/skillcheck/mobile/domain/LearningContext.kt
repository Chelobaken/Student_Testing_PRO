package org.santayn.skillcheck.mobile.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.santayn.skillcheck.mobile.core.util.nowInstant
import org.santayn.skillcheck.mobile.data.api.DepartmentsApi
import org.santayn.skillcheck.mobile.data.api.TeamsApi
import org.santayn.skillcheck.mobile.data.api.MembershipsApi
import org.santayn.skillcheck.mobile.data.api.SkillsApi
import org.santayn.skillcheck.mobile.data.api.MentoringApi
import org.santayn.skillcheck.mobile.data.model.EnrollmentDto
import org.santayn.skillcheck.mobile.data.model.DepartmentDto
import org.santayn.skillcheck.mobile.data.model.TeamDto
import org.santayn.skillcheck.mobile.data.model.MembershipDto
import org.santayn.skillcheck.mobile.data.model.SkillDto
import org.santayn.skillcheck.mobile.data.model.MentoringAssignmentDto
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Кэш справочных данных с TTL (frontend/src/utils/learningContextCache.js).
 * Сбрасывается при смене сессии/рабочей роли и после изменений данных.
 */
class ContextCache {
    private class Entry(val value: Any?, val expiresAt: Instant)

    private val mutex = Mutex()
    private val entries = mutableMapOf<String, Entry>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <T> load(key: String, ttl: Duration, loader: suspend () -> T): T {
        mutex.withLock {
            val cached = entries[key]
            if (cached != null && cached.expiresAt > nowInstant()) return cached.value as T
        }
        val value = loader()
        mutex.withLock { entries[key] = Entry(value, nowInstant() + ttl) }
        return value
    }

    suspend fun invalidate(prefix: String? = null) = mutex.withLock {
        if (prefix == null) entries.clear() else entries.keys.removeAll { it.startsWith(prefix) }
    }

    companion object {
        val LEARNING_CONTEXT_TTL = 30.seconds
        val REFERENCE_TTL = 5.minutes
    }
}

/** Ключи с одинаковым id оставляют последнее значение (uniqueEntitiesById). */
private fun <T> List<T>.uniqueBy(id: (T) -> Int): List<T> = associateBy(id).values.toList()

private val ruCollator: Comparator<String> = compareBy<String> { it.lowercase() }

fun <T> List<T>.sortedByName(name: (T) -> String): List<T> = sortedWith(compareBy(ruCollator) { name(it) })

// region Employee context (utils/employeeLearningContext.js)

const val EMPLOYEE_TEAM_ROLE = 1
const val MENTOR_SKILL_ROLE = 1
const val ACTIVE_STATUS = 1
private val ACTIVE_ENROLLMENT_STATUSES = setOf(1, 2)

fun MembershipDto.isActiveEmployeeTeamMembership() =
    role == EMPLOYEE_TEAM_ROLE && status == ACTIVE_STATUS && removedAtUtc == null

fun MentoringAssignmentDto.isActiveAssignment() = status == ACTIVE_STATUS

fun EnrollmentDto.isActiveEnrollment() = removedAtUtc == null && status in ACTIVE_ENROLLMENT_STATUSES

data class EmployeeLearningContext(
    val memberships: List<MembershipDto> = emptyList(),
    val teams: List<TeamDto> = emptyList(),
    val departments: List<DepartmentDto> = emptyList(),
    val assignments: List<MentoringAssignmentDto> = emptyList(),
    val enrollments: List<EnrollmentDto> = emptyList(),
    val skillMemberships: List<MembershipDto> = emptyList(),
    val skills: List<SkillDto> = emptyList(),
) {
    val hasActiveTeam: Boolean get() = memberships.isNotEmpty()

    /** Департамент навыка — через назначение → команду → департамент. */
    fun departmentIdForSkill(skillId: Int): Int? {
        val membershipIds = skillMemberships.filter { it.skillId == skillId }.map { it.id }.toSet()
        val teamId = assignments.firstOrNull { it.skillMembershipId in membershipIds }?.teamId
        return teams.firstOrNull { it.id == teamId }?.departmentId
    }
}

class EmployeeContextLoader(
    private val memberships: MembershipsApi,
    private val teams: TeamsApi,
    private val departments: DepartmentsApi,
    private val mentoring: MentoringApi,
    private val skills: SkillsApi,
    private val cache: ContextCache,
) {
    suspend fun load(personId: Int?): EmployeeLearningContext {
        if (personId == null || personId <= 0) return EmployeeLearningContext()
        return cache.load("employee:context:$personId", ContextCache.LEARNING_CONTEXT_TTL) { fetch(personId) }
    }

    private suspend fun fetch(personId: Int): EmployeeLearningContext = coroutineScope {
        val activeMemberships = memberships
            .getTeamMemberships(personId = personId, status = ACTIVE_STATUS, activeOnly = true)
            .filter { it.isActiveEmployeeTeamMembership() }
        if (activeMemberships.isEmpty()) return@coroutineScope EmployeeLearningContext()

        val teamIds = activeMemberships.mapNotNull { it.teamId }.distinct()

        val teamsDeferred = teamIds.map { id ->
            async { cache.load("team:$id", ContextCache.REFERENCE_TTL) { teams.getById(id) } }
        }
        val assignmentsDeferred = teamIds.map { id ->
            async { mentoring.getAssignments(teamId = id, status = ACTIVE_STATUS) }
        }
        val enrollmentsDeferred = activeMemberships.map { m ->
            async { mentoring.getEnrollments(teamMembershipId = m.id) }
        }

        val loadedTeams = teamsDeferred.awaitAll().uniqueBy { it.id }
        val teamAssignments = assignmentsDeferred.awaitAll().flatten()
            .filter { it.isActiveAssignment() }.uniqueBy { it.id }
        val enrollments = enrollmentsDeferred.awaitAll().flatten()
            .filter { it.isActiveEnrollment() }.uniqueBy { it.id }

        val knownAssignmentIds = teamAssignments.map { it.id }.toSet()
        val missingAssignmentIds = enrollments.mapNotNull { it.mentoringAssignmentId }
            .distinct().filter { it !in knownAssignmentIds }
        val departmentIds = loadedTeams.mapNotNull { it.departmentId }.distinct()

        val departmentsDeferred = departmentIds.map { id ->
            async { cache.load("department:$id", ContextCache.REFERENCE_TTL) { departments.getById(id) } }
        }
        val enrolledAssignmentsDeferred = missingAssignmentIds.map { id -> async { mentoring.getAssignment(id) } }

        val loadedDepartments = departmentsDeferred.awaitAll().uniqueBy { it.id }
        val enrolledAssignments = enrolledAssignmentsDeferred.awaitAll().filter { it.isActiveAssignment() }
        val assignments = (teamAssignments + enrolledAssignments).uniqueBy { it.id }

        val skillMembershipIds = assignments.mapNotNull { it.skillMembershipId }.distinct()
        val skillMemberships = skillMembershipIds.map { id ->
            async {
                cache.load("skill-membership:$id", ContextCache.REFERENCE_TTL) {
                    memberships.getSkillMembership(id)
                }
            }
        }.awaitAll().uniqueBy { it.id }

        val skillIds = skillMemberships.mapNotNull { it.skillId }.distinct()
        val loadedSkills = skillIds.map { id ->
            async { cache.load("skill:$id", ContextCache.REFERENCE_TTL) { skills.getById(id) } }
        }.awaitAll().uniqueBy { it.id }

        EmployeeLearningContext(
            memberships = activeMemberships,
            teams = loadedTeams.sortedByName { it.name },
            departments = loadedDepartments.sortedByName { it.name },
            assignments = assignments,
            enrollments = enrollments,
            skillMemberships = skillMemberships,
            skills = loadedSkills.sortedByName { it.name },
        )
    }
}

// endregion

// region Mentor context (utils/mentorSkillContext.js)

data class MentorSkillContext(
    val memberships: List<MembershipDto> = emptyList(),
    val skills: List<SkillDto> = emptyList(),
) {
    /** Membership наставника для навыка (первая по id, как во фронте). */
    fun membershipFor(skillId: Int?): MembershipDto? = memberships.firstOrNull { it.skillId == skillId }
}

class MentorContextLoader(
    private val memberships: MembershipsApi,
    private val skills: SkillsApi,
    private val cache: ContextCache,
) {
    /**
     * @param isAdmin в режиме администратора берутся все активные mentor-membership'ы.
     */
    suspend fun load(personId: Int?, isAdmin: Boolean): MentorSkillContext {
        if (!isAdmin && personId == null) {
            error("Не удалось определить наставника по текущему профилю.")
        }
        val key = "mentor:context:${if (isAdmin) "admin" else personId}"
        return cache.load(key, ContextCache.LEARNING_CONTEXT_TTL) {
            val list = memberships
                .getSkillMemberships(personId = if (isAdmin) null else personId, activeOnly = true)
                .filter { it.role == MENTOR_SKILL_ROLE }
                .sortedBy { it.id }
            val allowed = list.mapNotNull { it.skillId }.toSet()
            val skillList = if (allowed.isEmpty()) {
                emptyList()
            } else {
                skillCatalog().filter { it.id in allowed }.sortedByName { it.name }
            }
            MentorSkillContext(list, skillList)
        }
    }

    suspend fun skillCatalog(): List<SkillDto> =
        cache.load("skills:catalog", ContextCache.REFERENCE_TTL) { skills.getAll() }
}

// endregion
