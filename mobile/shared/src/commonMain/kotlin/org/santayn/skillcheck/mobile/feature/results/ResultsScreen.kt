package org.santayn.skillcheck.mobile.feature.results

import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.Banner
import org.santayn.skillcheck.mobile.core.ui.BaseViewModel
import org.santayn.skillcheck.mobile.core.ui.BusyButton
import org.santayn.skillcheck.mobile.core.ui.CollectMessages
import org.santayn.skillcheck.mobile.core.ui.EmptyState
import org.santayn.skillcheck.mobile.core.ui.LoadingState
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.SectionTitle
import org.santayn.skillcheck.mobile.core.ui.SelectField
import org.santayn.skillcheck.mobile.core.ui.SelectOption
import org.santayn.skillcheck.mobile.core.ui.StatGrid
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.core.util.formatDateTime
import org.santayn.skillcheck.mobile.core.util.formatNumber
import org.santayn.skillcheck.mobile.data.api.ArticlesApi
import org.santayn.skillcheck.mobile.data.api.ResultsApi
import org.santayn.skillcheck.mobile.data.api.SkillsApi
import org.santayn.skillcheck.mobile.data.model.ResultAttemptDto
import org.santayn.skillcheck.mobile.data.model.ResultDataDto
import org.santayn.skillcheck.mobile.domain.GradingStatus
import org.santayn.skillcheck.mobile.domain.bestAttempt
import org.santayn.skillcheck.mobile.domain.gradingStatusNormalized
import org.santayn.skillcheck.mobile.domain.scoreSummary
import org.santayn.skillcheck.mobile.domain.score
import org.santayn.skillcheck.mobile.domain.sortedByName
import org.santayn.skillcheck.mobile.feature.assessments.AnswerView
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import org.santayn.skillcheck.mobile.data.model.ResultItemDto
import org.santayn.skillcheck.mobile.data.model.ReviewStatus

/*
 * Результаты — views/results/ResultsView.vue, composables/results.
 */

data class ResultFilters(
    val skills: List<SelectOption<Int>> = emptyList(),
    val articles: List<SelectOption<Int>> = emptyList(),
    val assessments: List<SelectOption<Int>> = emptyList(),
    val teams: List<SelectOption<Int>> = emptyList(),
    val employees: List<SelectOption<Int>> = emptyList(),
    val skillId: Int? = null,
    val articleId: Int? = null,
    val assessmentId: Int? = null,
    val teamId: Int? = null,
    val employeeId: Int? = null,
    val loadingOptions: Boolean = false,
)

data class ResultsUiState(
    val filters: ResultFilters = ResultFilters(),
    val loading: Boolean = false,
    val error: String? = null,
    val data: ResultDataDto? = null,
    /** Для сотрудника: ассессменты из полученных попыток. */
    val employeeAssessments: List<SelectOption<Int>> = emptyList(),
)

class ResultsViewModel(
    private val role: WorkspaceRole,
    private val results: ResultsApi,
    private val skillsApi: SkillsApi,
    private val articlesApi: ArticlesApi,
) : BaseViewModel() {

    val mentorMode = role != WorkspaceRole.EMPLOYEE
    private val isAdmin = role == WorkspaceRole.ADMIN

    private val _state = MutableStateFlow(ResultsUiState())
    val state = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        loadSkills()
        if (!mentorMode) loadResults()
    }

    /** Связь восстановилась: догружаем то, что не загрузилось, и обновляем списки. */
    fun reloadAfterReconnect() {
        val current = _state.value
        if (current.filters.skills.isEmpty()) loadSkills()
        if (!mentorMode || current.data != null || current.error != null) loadResults()
    }

    private fun setFilters(transform: (ResultFilters) -> ResultFilters) =
        _state.update { it.copy(filters = transform(it.filters)) }

    private fun loadSkills() {
        setFilters { it.copy(loadingOptions = true) }
        launchSafe(onError = {
            setFilters { f -> f.copy(loadingOptions = false) }
            toast(it.userMessage("Не удалось загрузить навыки"))
        }) {
            val options = when {
                !mentorMode -> results.getEmployeeSkills().map { SelectOption(it.id, it.name) }
                isAdmin -> skillsApi.getAll().sortedByName { it.name }.map { SelectOption(it.id, it.name) }
                else -> results.getMentorSkills().map { SelectOption(it.id, it.name) }
            }
            setFilters { it.copy(skills = options, loadingOptions = false) }
        }
    }

    fun selectSkill(id: Int?) {
        setFilters {
            it.copy(skillId = id, articleId = null, assessmentId = null, teamId = null, employeeId = null,
                articles = emptyList(), assessments = emptyList(), teams = emptyList(), employees = emptyList())
        }
        _state.update { it.copy(data = null) }
        if (!mentorMode) {
            setFilters { it.copy(assessmentId = null) }
            loadResults()
            return
        }
        if (id == null) return
        loadOptions {
            val articles = if (isAdmin) {
                articlesApi.getAll(skillId = id).sortedBy { it.ordinal }.map { SelectOption(it.id, "${it.ordinal}. ${it.title}") }
            } else {
                results.getMentorArticles(id).sortedBy { it.ordinal }.map {
                    SelectOption(it.id, "${it.ordinal}. ${it.title}", it.courseName?.let { c -> "$c, версия ${it.versionNumber}" })
                }
            }
            setFilters { it.copy(articles = articles) }
        }
    }

    fun selectArticle(id: Int?) {
        setFilters { it.copy(articleId = id, assessmentId = null, teamId = null, employeeId = null, assessments = emptyList(), teams = emptyList(), employees = emptyList()) }
        _state.update { it.copy(data = null) }
        if (id == null) return
        loadOptions {
            val assessments = if (isAdmin) {
                articlesApi.getAssessments(id).map { SelectOption(it.id, it.title) }
            } else {
                results.getMentorAssessments(id).map { SelectOption(it.id, it.title) }
            }
            setFilters { it.copy(assessments = assessments) }
        }
    }

    fun selectAssessment(id: Int?) {
        if (!mentorMode) {
            setFilters { it.copy(assessmentId = id) }
            loadResults()
            return
        }
        setFilters { it.copy(assessmentId = id, teamId = null, employeeId = null, teams = emptyList(), employees = emptyList()) }
        _state.update { it.copy(data = null) }
        if (id == null) return
        loadOptions {
            val teams = results.getMentorTeams(id).map { SelectOption(it.id, it.name, it.code) }
            setFilters { it.copy(teams = teams) }
        }
    }

    fun selectTeam(id: Int?) {
        setFilters { it.copy(teamId = id, employeeId = null, employees = emptyList()) }
        _state.update { it.copy(data = null) }
        if (id == null) return
        loadOptions {
            val employees = results.getMentorEmployees(id).map { SelectOption(it.id, it.displayName, it.email) }
            setFilters { it.copy(employees = employees) }
        }
    }

    fun selectEmployee(id: Int?) {
        setFilters { it.copy(employeeId = id) }
        _state.update { it.copy(data = null) }
    }

    private fun loadOptions(block: suspend () -> Unit) {
        setFilters { it.copy(loadingOptions = true) }
        launchSafe(onError = {
            setFilters { f -> f.copy(loadingOptions = false) }
            toast(it.userMessage("Не удалось загрузить варианты фильтра"))
        }) {
            block()
            setFilters { it.copy(loadingOptions = false) }
        }
    }

    fun loadResults() {
        val f = _state.value.filters
        loadJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        loadJob = launchSafe(onError = {
            _state.update { s -> s.copy(loading = false, error = it.userMessage("Не удалось загрузить результаты тестирования.")) }
        }) {
            val data = if (mentorMode) {
                results.getMentorData(f.skillId, f.articleId, f.assessmentId, f.teamId, f.employeeId)
            } else {
                results.getEmployeeData(skillId = f.skillId, assessmentId = f.assessmentId)
            }
            _state.update { s ->
                val assessments = if (!mentorMode && f.assessmentId == null) {
                    data.attempts.mapNotNull { a -> a.assessmentId?.let { SelectOption(it, a.assessmentName ?: "Ассессмент #$it") } }
                        .distinctBy { it.value }
                } else {
                    s.employeeAssessments
                }
                s.copy(loading = false, data = data, employeeAssessments = assessments)
            }
        }
    }
}

@Composable
fun ResultsScreen(role: WorkspaceRole, navigator: AppNavigator) {
    val vm = koinViewModel<ResultsViewModel> { parametersOf(role) }
    ReloadOnReconnect { vm.reloadAfterReconnect() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    val f = state.filters

    AppScreen(title = "Результаты", onBack = if (role == WorkspaceRole.ADMIN) navigator::back else null) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item {
                AppCard {
                    Text(
                        if (vm.mentorMode) {
                            "Выберите навык, статью, ассессмент, команду и сотрудника и нажмите «Показать результаты»."
                        } else {
                            "Необязательно: сузьте список до навыка или конкретного ассессмента."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SelectField("Навык", f.skills, f.skillId, vm::selectSkill, allowClear = true, placeholder = "Все навыки")
                    if (vm.mentorMode) {
                        SelectField("Статья", f.articles, f.articleId, vm::selectArticle, allowClear = true,
                            enabled = f.skillId != null, placeholder = "Все статьи")
                        SelectField("Ассессмент", f.assessments, f.assessmentId, vm::selectAssessment, allowClear = true,
                            enabled = f.articleId != null, placeholder = "Все ассессменты")
                        SelectField("Команда", f.teams, f.teamId, vm::selectTeam, allowClear = true,
                            enabled = f.assessmentId != null, placeholder = "Все команды")
                        SelectField("Сотрудник", f.employees, f.employeeId, vm::selectEmployee, allowClear = true,
                            enabled = f.teamId != null, placeholder = "Все сотрудники")
                        BusyButton(
                            "Показать результаты",
                            onClick = vm::loadResults,
                            busy = state.loading,
                            enabled = f.skillId != null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        SelectField("Ассессмент", state.employeeAssessments, f.assessmentId, vm::selectAssessment, allowClear = true,
                            placeholder = "Все ассессменты")
                    }
                }
            }

            if (state.error != null) item { Banner(state.error!!, Tone.DANGER) }

            val data = state.data
            if (state.loading && data == null) {
                item { LoadingState(Modifier.fillMaxWidth()) }
            } else if (data != null) {
                item { SummaryCard(data, vm.mentorMode, f.assessmentId != null) }
                if (data.attempts.isEmpty()) {
                    item { EmptyState("Попыток нет", message = "Завершённых попыток по выбранным фильтрам нет.", icon = Icons.Default.Assessment) }
                } else {
                    item { SectionTitle("Попытки (${data.attempts.size})") }
                    items(data.attempts, key = { it.attemptId }) { attempt ->
                        AttemptCard(attempt, showEmployee = vm.mentorMode)
                    }
                }
            } else if (vm.mentorMode) {
                item { EmptyState("Результаты не загружены", message = "Выберите фильтры и нажмите «Показать результаты».") }
            }
        }
    }
}

@Composable
private fun SummaryCard(data: ResultDataDto, mentorMode: Boolean, assessmentSelected: Boolean) {
    AppCard {
        listOfNotNull(data.selectedAssessmentName, data.selectedTeamName, data.selectedEmployeeName)
            .filter { it.isNotBlank() }
            .takeIf { it.isNotEmpty() }
            ?.let { Text(it.joinToString(" · "), style = MaterialTheme.typography.titleSmall) }
        val stats = data.stats
        if (!mentorMode && assessmentSelected) {
            val best = bestAttempt(data.attempts)
            if (best != null) {
                val s = best.scoreSummary()
                Text("Лучшая попытка №${best.attemptOrdinal}", style = MaterialTheme.typography.titleMedium)
                StatGrid(
                    listOf(
                        "Баллы" to "${formatNumber(s.score)} из ${formatNumber(s.maxScore)}",
                        "Процент" to "${formatNumber(s.percent)}%",
                        "Полностью верных" to "${stats?.right ?: 0} из ${stats?.total ?: 0}",
                        "Попыток" to "${data.attempts.size}",
                    )
                )
                return@AppCard
            }
        }
        StatGrid(
            listOf(
                "Попыток" to "${data.attempts.size}",
                "Правильных" to "${stats?.right ?: 0} из ${stats?.total ?: 0}",
                "Процент" to "${formatNumber(stats?.percent)}%",
            )
        )
        if (!mentorMode && !assessmentSelected && data.attempts.isNotEmpty()) {
            Text(
                "Выберите конкретный ассессмент — итог будет показан по его лучшей попытке.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Состояние проверки свободного ответа и комментарии ИИ и наставника. */
@Composable
private fun ReviewDetails(item: ResultItemDto, mentorMode: Boolean) {
    val status = item.reviewStatus
    if (mentorMode && status != null && status != "none") {
        StatusChip(
            ReviewStatus.title(status),
            if (status == ReviewStatus.NEEDS_MENTOR) Tone.WARNING else Tone.INFO,
            busy = status == ReviewStatus.AI_PENDING,
        )
    }
    item.mentorComment?.takeIf { it.isNotBlank() }?.let { Banner(it, Tone.PRIMARY, title = "Комментарий наставника") }
    item.aiFeedback?.takeIf { it.isNotBlank() }?.let { Banner(it, Tone.INFO, title = "Комментарий ИИ") }
}

/** Попытка с раскрывающимися ответами (components/results/ResultAttemptCard.vue). */
@Composable
private fun AttemptCard(attempt: ResultAttemptDto, showEmployee: Boolean) {
    var expanded by rememberSaveable(attempt.attemptId) { mutableStateOf(false) }
    val summary = attempt.scoreSummary()
    AppCard(
        onClick = { expanded = !expanded },
        modifier = Modifier.semantics { stateDescription = if (expanded) "подробности открыты" else "подробности скрыты" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(attempt.assessmentName ?: "Ассессмент", style = MaterialTheme.typography.titleMedium)
                val meta = listOfNotNull(
                    if (showEmployee) attempt.employeeName else null,
                    "Попытка №${attempt.attemptOrdinal}",
                    attempt.completedAt?.let { formatDateTime(it) },
                ).joinToString(" · ")
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusChip(
                "${formatNumber(summary.score)} / ${formatNumber(summary.maxScore)} (${formatNumber(summary.percent)}%)",
                when {
                    // Пока часть ответов проверяется, итог не окончательный — без «красной» оценки.
                    summary.pending > 0 -> Tone.NEUTRAL
                    summary.percent >= 80 -> Tone.SUCCESS
                    summary.percent >= 50 -> Tone.WARNING
                    else -> Tone.DANGER
                },
            )
            if (summary.correct > 0) StatusChip("Верно: ${summary.correct}", Tone.SUCCESS)
            if (summary.partial > 0) StatusChip("Частично: ${summary.partial}", Tone.WARNING)
            if (summary.incorrect > 0) StatusChip("Неверно: ${summary.incorrect}", Tone.DANGER)
            if (summary.pending > 0) StatusChip("На проверке: ${summary.pending}", Tone.INFO)
        }
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                attempt.results.forEachIndexed { index, item ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val status = item.gradingStatusNormalized()
                    val score = item.score()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Вопрос ${index + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (status == GradingStatus.PENDING) {
                            val byAi = item.reviewStatus == ReviewStatus.AI_PENDING
                            StatusChip(if (byAi) "Проверяет ИИ" else "У наставника", Tone.INFO, busy = byAi)
                        } else {
                            StatusChip(
                                "${status.label} · ${formatNumber(score.awarded)}/${formatNumber(score.maximum)}",
                                when (status) {
                                    GradingStatus.CORRECT -> Tone.SUCCESS
                                    GradingStatus.PARTIAL -> Tone.WARNING
                                    else -> Tone.DANGER
                                },
                            )
                        }
                    }
                    Text(item.questionText.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    AnswerView(item.givenAnswer, item.correctAnswer)
                    if (!item.gradingNote.isNullOrBlank()) {
                        Text(
                            item.gradingNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ReviewDetails(item, mentorMode = showEmployee)
                }
            }
        }
    }
}
