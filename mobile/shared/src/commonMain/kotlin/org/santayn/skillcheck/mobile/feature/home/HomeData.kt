package org.santayn.skillcheck.mobile.feature.home

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.session.SessionManager
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.BaseViewModel
import org.santayn.skillcheck.mobile.core.ui.LoadState
import org.santayn.skillcheck.mobile.core.util.nowInstant
import org.santayn.skillcheck.mobile.core.util.parseInstantOrNull
import org.santayn.skillcheck.mobile.data.api.ResultsApi
import org.santayn.skillcheck.mobile.domain.EmployeeContextLoader
import org.santayn.skillcheck.mobile.domain.scoreSummary
import org.santayn.skillcheck.mobile.feature.learning.SkillItem
import org.santayn.skillcheck.mobile.navigation.MenuEntry
import org.santayn.skillcheck.mobile.navigation.Menus

/*
 * Данные главной — общие для всех тем оформления. Каждая тема рисует их по-своему
 * (BusinessHome.kt и т. д.), но загружает одинаково.
 */

/** Последняя завершённая попытка сотрудника. */
data class LastAttempt(
    val assessmentName: String,
    val percent: Double,
    val completedAt: String?,
)

/** Данные главной сотрудника. */
data class EmployeeHome(
    /** «Команда разработки · ИТ-департамент». */
    val contextLine: String?,
    val skills: List<SkillItem>,
    val lastAttempt: LastAttempt?,
    /** Пояснение, если навыков нет (нет команды / не назначены). */
    val emptyReason: String?,
    /** Сколько дней подряд сотрудник завершал ассессменты, см. [streakDays]; 0 — серии нет. */
    val streakDays: Int = 0,
)

class HomeViewModel(
    private val role: WorkspaceRole,
    private val session: SessionManager,
    private val employeeLoader: EmployeeContextLoader,
    private val results: ResultsApi,
) : BaseViewModel() {

    /** Только для сотрудника: у наставника и админа главная — меню разделов. */
    private val _employee = MutableStateFlow<LoadState<EmployeeHome>>(LoadState.Loading)
    val employee = _employee.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (role != WorkspaceRole.EMPLOYEE) return
        if (_employee.value !is LoadState.Ready) _employee.value = LoadState.Loading
        launchSafe(onError = { e ->
            if (_employee.value !is LoadState.Ready) _employee.value = LoadState.Error(e.userMessage())
        }) {
            coroutineScope {
                val context = async { employeeLoader.load(session.currentUser?.personId) }
                // Результаты — дополнительная информация: их ошибка не должна ломать главную.
                val attempts = async { runCatching { results.getEmployeeData() }.getOrNull()?.attempts.orEmpty() }
                val ctx = context.await()
                val allAttempts = attempts.await()
                val last = allAttempts
                    .maxByOrNull { parseInstantOrNull(it.completedAt)?.toEpochMilliseconds() ?: Long.MIN_VALUE }
                val zone = TimeZone.currentSystemDefault()
                _employee.value = LoadState.Ready(
                    EmployeeHome(
                        contextLine = listOf(
                            ctx.teams.joinToString(", ") { it.name },
                            ctx.departments.joinToString(", ") { it.name },
                        ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null },
                        skills = ctx.skills.map { SkillItem(it.id, it.name, it.description, ctx.departmentIdForSkill(it.id)) },
                        lastAttempt = last?.let {
                            LastAttempt(it.assessmentName ?: "Ассессмент", it.scoreSummary().percent, it.completedAt)
                        },
                        emptyReason = when {
                            !ctx.hasActiveTeam -> "Вы пока не состоите в учебной команде. Обратитесь к администратору."
                            ctx.skills.isEmpty() -> "Для вашей команды пока не назначены навыки."
                            else -> null
                        },
                        streakDays = streakDays(
                            completedAt = allAttempts.mapNotNull { parseInstantOrNull(it.completedAt) },
                            today = nowInstant().toLocalDateTime(zone).date,
                            zone = zone,
                        ),
                    )
                )
            }
        }
    }
}

/**
 * Сколько дней подряд (по местному времени) сотрудник завершал хотя бы одну попытку.
 * Серия жива, если последняя попытка сегодня или вчера; иначе 0.
 */
fun streakDays(completedAt: List<Instant>, today: LocalDate, zone: TimeZone): Int {
    val days = completedAt.map { it.toLocalDateTime(zone).date }.toSet()
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    var day = when {
        today in days -> today
        yesterday in days -> yesterday
        else -> return 0
    }
    var count = 0
    while (day in days) {
        count++
        day = day.minus(1, DateTimeUnit.DAY)
    }
    return count
}

/** «1 день подряд», «2 дня подряд», «5 дней подряд». */
fun streakLabel(days: Int): String = "$days ${plural(days, "день", "дня", "дней")} подряд"

/** «навык», «навыка», «навыков». */
internal fun skillsWord(count: Int): String = plural(count, "навык", "навыка", "навыков")

private fun plural(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

/** Разделы меню главной для наставника и администратора (HomeView.vue). */
fun homeSections(role: WorkspaceRole): List<Pair<String, List<MenuEntry>>> = when (role) {
    WorkspaceRole.EMPLOYEE -> emptyList()
    WorkspaceRole.MENTOR -> listOf(
        "Учебный контент" to Menus.mentorContent,
        "Работа" to listOf(
            Menus.mentorWorkload,
            Menus.skills.copy(title = "Мои навыки", description = "Навыки, за которыми вы закреплены"),
            Menus.results.copy(description = "Результаты сотрудников по вашим ассессментам"),
        ),
    )
    WorkspaceRole.ADMIN -> listOf(
        "Обзор" to listOf(
            Menus.results.copy(description = "Результаты по всем навыкам"),
            Menus.skills.copy(title = "Доступные навыки", description = "Каталог навыков"),
        ),
        "Корпоративная структура" to Menus.adminStructure,
        "Учебный контент" to Menus.mentorContent,
        "Управление доступом" to Menus.adminAccess,
    )
}

/** Имя для приветствия: имя персоны, иначе первое слово отображаемого имени. */
fun greetingName(firstName: String?, displayName: String): String =
    firstName?.takeIf { it.isNotBlank() } ?: displayName.split(' ').lastOrNull { it.isNotBlank() } ?: displayName

/** «Информатика» → «Ин», «Базы данных» → «БД». */
internal fun initials(name: String): String {
    val words = name.split(' ', '-').filter { it.isNotBlank() }
    return when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase()
        words.isNotEmpty() -> words[0].take(2).replaceFirstChar { it.uppercase() }
        else -> "?"
    }
}
