package org.santayn.skillcheck.mobile.feature.mentor

import androidx.compose.foundation.selection.selectableGroup
import org.santayn.skillcheck.mobile.core.ui.RadioRow
import org.santayn.skillcheck.mobile.data.api.CoursesApi
import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.rememberUnsavedChangesGuard
import org.santayn.skillcheck.mobile.core.ui.Banner
import org.santayn.skillcheck.mobile.core.ui.BaseViewModel
import org.santayn.skillcheck.mobile.core.ui.BusyButton
import org.santayn.skillcheck.mobile.core.ui.CollectMessages
import org.santayn.skillcheck.mobile.core.ui.DateField
import org.santayn.skillcheck.mobile.core.ui.FormField
import org.santayn.skillcheck.mobile.core.ui.MultiSelectField
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.SectionTitle
import org.santayn.skillcheck.mobile.core.ui.SelectField
import org.santayn.skillcheck.mobile.core.ui.SelectOption
import org.santayn.skillcheck.mobile.core.ui.StatGrid
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.endOfDayUtcIso
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.core.ui.startOfDayUtcIso
import org.santayn.skillcheck.mobile.core.util.nowInstant
import org.santayn.skillcheck.mobile.data.api.TeamsApi
import org.santayn.skillcheck.mobile.data.api.QuestionsApi
import org.santayn.skillcheck.mobile.data.api.MentoringApi
import org.santayn.skillcheck.mobile.data.api.AssessmentsApi
import org.santayn.skillcheck.mobile.data.api.TopicsApi
import org.santayn.skillcheck.mobile.data.model.QuestionDto
import org.santayn.skillcheck.mobile.data.model.QuestionType
import org.santayn.skillcheck.mobile.data.model.SelectionRuleRequest
import org.santayn.skillcheck.mobile.data.model.AssessmentAssignmentRequest
import org.santayn.skillcheck.mobile.data.model.AssessmentAssignmentStatus
import org.santayn.skillcheck.mobile.data.model.AssessmentRequest
import org.santayn.skillcheck.mobile.data.model.TopicDto
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import org.santayn.skillcheck.mobile.navigation.MentorAssessmentCreateRoute
import org.santayn.skillcheck.mobile.core.ui.SwitchRow

/*
 * Мастер создания ассессмента — views/mentor/AssessmentEditorView.vue,
 * composables/assessments/useAssessmentEditorState.js, useAssessmentEditorSaveFlow.js, utils/createAssessmentWithAssignments.js.
 */

/** Команда и учебные назначения наставника в ней. */
data class TeamTarget(val teamId: Int, val name: String, val assignmentIds: List<Int>)

/**
 * Кому назначается ассессмент (AssessmentAssignment.scope).
 * TEAMS — scope 4, по назначению на каждую нагрузку наставников выбранных команд;
 * COURSE_VERSION — scope 2, одно назначение на версию курса: ассессмент видят все команды, которым выдана версия.
 */
enum class AssignTarget(val label: String) { TEAMS("Командам"), COURSE_VERSION("Версии курса") }

data class AssessmentForm(
    val title: String = "",
    val description: String = "",
    val questionCount: String = "1",
    val attemptsAllowed: String = "1",
    val textCount: String = "0",
    val singleCount: String = "0",
    val multipleCount: String = "0",
    val matchingCount: String = "0",
    val showAiFeedback: Boolean = true,
    val status: Int = AssessmentAssignmentStatus.ACTIVE,
    val availableFrom: LocalDate? = null,
    val availableUntil: LocalDate? = null,
)

data class AssessmentEditorUiState(
    val topics: List<TopicDto> = emptyList(),
    val topicId: Int? = null,
    val teams: List<TeamTarget> = emptyList(),
    val selectedTeams: Set<Int> = emptySet(),
    val target: AssignTarget = AssignTarget.TEAMS,
    val versions: List<CourseVersionOption> = emptyList(),
    val versionId: Int? = null,
    val questions: List<QuestionDto> = emptyList(),
    val loadingContext: Boolean = false,
    val form: AssessmentForm = AssessmentForm(),
    val saving: Boolean = false,
    val notice: Pair<Tone, String>? = null,
)

class AssessmentEditorViewModel(
    private val route: MentorAssessmentCreateRoute,
    val skills: MentorSkillsHolder,
    private val topicsApi: TopicsApi,
    private val mentoring: MentoringApi,
    private val teamsApi: TeamsApi,
    private val questionsApi: QuestionsApi,
    private val assessmentsApi: AssessmentsApi,
    private val coursesApi: CoursesApi,
) : BaseViewModel() {
    private val _state = MutableStateFlow(AssessmentEditorUiState(form = defaultForm()))
    val state = _state.asStateFlow()

    /** Форма, с которой начато создание ассессмента (после создания — снова пустая). */
    private var baselineForm = _state.value.form

    /** Параметры ассессмента введены, но ассессмент не создан. */
    fun hasUnsavedChanges(s: AssessmentEditorUiState) = !s.saving && s.form != baselineForm

    init {
        launchSafe {
            skills.load(preferredSkillId = route.skillId)
            loadContext(route.topicId)
        }
    }

    /** Связь восстановилась: догружаем справочники, если они не загрузились. Введённые данные не сбрасываются. */
    fun reloadAfterReconnect() {
        if (!skills.needsLoad) return
        launchSafe {
            skills.load(preferredSkillId = route.skillId)
            loadContext(route.topicId)
        }
    }

    private fun defaultForm(): AssessmentForm {
        val today = nowInstant().toLocalDateTime(TimeZone.currentSystemDefault()).date
        return AssessmentForm(availableFrom = today, availableUntil = today.plus(DatePeriod(days = 30)))
    }

    fun selectMembership(id: Int?) {
        skills.select(id)
        launchSafe { loadContext(null) }
    }

    private suspend fun loadContext(preferredTopicId: Int?) = coroutineScope {
        val membershipId = skills.state.value.selectedMembershipId
        _state.update {
            it.copy(
                topics = emptyList(), topicId = null, teams = emptyList(), selectedTeams = emptySet(), questions = emptyList(),
                versions = emptyList(), versionId = null,
            )
        }
        if (membershipId == null) return@coroutineScope
        _state.update { it.copy(loadingContext = true) }
        try {
            val topicsDeferred = async { topicsApi.getAll(skillMembershipId = membershipId) }
            val assignmentsDeferred = async { mentoring.getAssignments(skillMembershipId = membershipId, status = 1) }
            val topics = topicsDeferred.await().sortedWith(compareBy({ it.ordinal }, { it.id }))
            val assignments = assignmentsDeferred.await()
            val byTeam = assignments.filter { it.teamId != null }.groupBy { it.teamId!! }
            val teams = byTeam.keys.map { id -> async { runCatching { teamsApi.getById(id) }.getOrNull() } }.awaitAll()
                .filterNotNull().associateBy { it.id }
            val targets = byTeam.map { (teamId, list) ->
                TeamTarget(teamId, teams[teamId]?.name ?: "Команда #$teamId", list.map { it.id }.distinct())
            }.sortedBy { it.name.lowercase() }
            val topicId = topics.firstOrNull { it.id == preferredTopicId }?.id
            val versions = runCatching { loadVersions(skills.state.value.selectedSkillId) }.getOrDefault(emptyList())
            _state.update { it.copy(topics = topics, teams = targets, topicId = topicId, versions = versions, loadingContext = false) }
            if (topicId != null) loadQuestions(topicId)
        } catch (e: Exception) {
            _state.update { it.copy(loadingContext = false, notice = Tone.DANGER to e.userMessage()) }
        }
    }

    fun selectTopic(id: Int?) {
        _state.update { it.copy(topicId = id, questions = emptyList()) }
        if (id != null) launchSafe { loadQuestions(id) }
    }

    private suspend fun loadQuestions(topicId: Int) {
        val questions = questionsApi.getAll(topicId = topicId)
        _state.update { if (it.topicId == topicId) it.copy(questions = questions) else it }
    }

    /** Версии шаблонов курса навыка — для назначения ассессмента на версию. */
    private suspend fun loadVersions(skillId: Int?): List<CourseVersionOption> = coroutineScope {
        if (skillId == null) return@coroutineScope emptyList()
        coursesApi.getTemplates(skillId).map { template ->
            async { coursesApi.getVersions(template.id).map { CourseVersionOption(it, template.name) } }
        }.awaitAll().flatten().sortedWith(compareBy({ it.templateName.lowercase() }, { -it.version.versionNumber }))
    }

    fun setTeams(ids: Set<Int>) = _state.update { it.copy(selectedTeams = ids) }

    fun setTarget(target: AssignTarget) = _state.update { it.copy(target = target, notice = null) }

    fun setVersion(id: Int?) = _state.update { it.copy(versionId = id, notice = null) }

    fun updateForm(transform: (AssessmentForm) -> AssessmentForm) = _state.update { it.copy(form = transform(it.form), notice = null) }

    data class Counts(val total: Int, val single: Int, val multiple: Int, val matching: Int, val text: Int)

    fun counts(questions: List<QuestionDto>): Counts {
        val active = questions.filter { it.active }
        return Counts(
            total = active.size,
            single = active.count { it.type == QuestionType.SINGLE },
            multiple = active.count { it.type == QuestionType.MULTIPLE },
            matching = active.count { it.type == QuestionType.MATCHING },
            text = active.count { it.type == QuestionType.TEXT },
        )
    }

    private fun String.num() = toIntOrNull() ?: 0

    fun fixedCount(form: AssessmentForm) = form.textCount.num() + form.singleCount.num() + form.multipleCount.num() + form.matchingCount.num()

    /** useAssessmentEditorState.validationError. */
    private fun validationError(s: AssessmentEditorUiState): String? {
        val f = s.form
        val total = f.questionCount.num()
        val c = counts(s.questions)
        return when {
            skills.state.value.selected == null || s.topicId == null -> "Выберите навык и тему."
            s.target == AssignTarget.TEAMS && s.selectedTeams.isEmpty() -> "Выберите хотя бы одну команду."
            s.target == AssignTarget.COURSE_VERSION && s.versionId == null -> "Выберите версию курса."
            total < 1 -> "Количество вопросов должно быть больше нуля."
            fixedCount(f) > total -> "Сумма вопросов по типам не может превышать общее количество."
            c.total < total -> "В теме недостаточно активных вопросов."
            c.text < f.textCount.num() || c.single < f.singleCount.num() ||
                c.multiple < f.multipleCount.num() || c.matching < f.matchingCount.num() ->
                "В теме недостаточно вопросов выбранных типов."
            f.title.isBlank() -> "Введите название ассессмента."
            f.availableFrom == null || f.availableUntil == null -> "Укажите период доступности ассессмента."
            f.availableFrom > f.availableUntil -> "Дата окончания должна быть не раньше даты начала."
            else -> null
        }
    }

    fun create() {
        val s = _state.value
        validationError(s)?.let { msg ->
            _state.update { it.copy(notice = Tone.DANGER to msg) }
            return
        }
        val assignmentIds = s.teams.filter { it.teamId in s.selectedTeams }.flatMap { it.assignmentIds }.distinct()
        if (s.target == AssignTarget.TEAMS && assignmentIds.isEmpty()) {
            _state.update { it.copy(notice = Tone.DANGER to "Не удалось определить учебные назначения для выбранных команд.") }
            return
        }
        val f = s.form
        val total = f.questionCount.num()
        _state.update { it.copy(saving = true, notice = null) }
        launchSafe(onError = { e -> _state.update { it.copy(saving = false, notice = Tone.DANGER to e.userMessage("Не удалось создать ассессмент")) } }) {
            skills.ensureSelectedActive()
            val assessment = assessmentsApi.create(
                AssessmentRequest(
                    title = f.title.trim(),
                    description = f.description.trim().ifBlank { null },
                    duration = null,
                    attemptsAllowed = f.attemptsAllowed.num().coerceAtLeast(1),
                    questionCount = total,
                    selectionRules = listOf(
                        SelectionRuleRequest(
                            courseArticleId = null,
                            topicId = s.topicId,
                            questionCount = total,
                            textQuestionCount = f.textCount.num(),
                            singleAnswerQuestionCount = f.singleCount.num(),
                            multipleAnswerQuestionCount = f.multipleCount.num(),
                            matchingQuestionCount = f.matchingCount.num(),
                            ordinal = 1,
                        )
                    ),
                    showAiFeedback = f.showAiFeedback,
                )
            )
            val requests = when (s.target) {
                AssignTarget.TEAMS -> assignmentIds.map { assignmentId ->
                    AssessmentAssignmentRequest(
                        scope = 4,
                        courseVersionId = null,
                        courseArticleId = null,
                        mentoringAssignmentId = assignmentId,
                        availableFromUtc = f.availableFrom!!.startOfDayUtcIso(),
                        availableUntilUtc = f.availableUntil!!.endOfDayUtcIso(),
                        status = f.status,
                    )
                }
                AssignTarget.COURSE_VERSION -> listOf(
                    AssessmentAssignmentRequest(
                        scope = 2,
                        courseVersionId = s.versionId,
                        courseArticleId = null,
                        mentoringAssignmentId = null,
                        availableFromUtc = f.availableFrom!!.startOfDayUtcIso(),
                        availableUntilUtc = f.availableUntil!!.endOfDayUtcIso(),
                        status = f.status,
                    )
                )
            }
            try {
                requests.forEach { request -> assessmentsApi.createAssignments(assessment.id, request) }
            } catch (cause: Exception) {
                // Откат: удаляем созданный ассессмент (createAssessmentWithAssignments.js).
                val rollback = runCatching { assessmentsApi.delete(assessment.id) }
                val base = cause.userMessage("Не удалось создать назначение ассессмента")
                val message = if (rollback.isSuccess) {
                    "$base. Создание ассессмента отменено, частичные назначения удалены."
                } else {
                    "$base. Не удалось автоматически удалить незавершённый ассессмент #${assessment.id}. " +
                        "Не создавайте ассессмент повторно, пока ассессмент #${assessment.id} не будет удалён вручную."
                }
                _state.update { it.copy(saving = false, notice = Tone.DANGER to message) }
                return@launchSafe
            }
            _state.update {
                it.copy(
                    saving = false,
                    notice = Tone.SUCCESS to when (s.target) {
                        AssignTarget.TEAMS -> "Ассессмент #${assessment.id} создан и назначен выбранным командам. "
                        AssignTarget.COURSE_VERSION -> "Ассессмент #${assessment.id} создан и назначен версии курса " +
                            "«${s.versions.firstOrNull { it.version.id == s.versionId }?.label}»: его получат все команды, " +
                            "которым выдана эта версия. "
                    } + "Привяжите его к статье в разделе «Статьи», чтобы сотрудники увидели ассессмент.",
                    form = defaultForm().also { form -> baselineForm = form },
                    selectedTeams = emptySet(),
                )
            }
        }
    }
}

@Composable
fun AssessmentEditorScreen(route: MentorAssessmentCreateRoute, role: WorkspaceRole, navigator: AppNavigator) {
    val vm = koinViewModel<AssessmentEditorViewModel>(key = "assessment-create-${route.skillId}-${route.topicId}") { parametersOf(route, role) }
    ReloadOnReconnect { vm.reloadAfterReconnect() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    val picker by vm.skills.state.collectAsState()
    val f = state.form
    val counts = vm.counts(state.questions)

    val requestBack = rememberUnsavedChangesGuard(
        dirty = vm.hasUnsavedChanges(state),
        onLeave = navigator::back,
        title = "Ассессмент не создан",
        message = "Введённые параметры ассессмента будут потеряны.",
    )

    AppScreen(title = "Создать ассессмент", onBack = requestBack) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item {
                StepCard("1. Навык, команды и тема") {
                    MentorSkillSelector(picker, vm::selectMembership, vm.skills.isAdmin)
                    if (picker.selected != null) {
                        Column(Modifier.selectableGroup()) {
                            Text("Кому назначить", style = MaterialTheme.typography.labelLarge)
                            AssignTarget.entries.forEach { t ->
                                RadioRow(t.label, state.target == t, { vm.setTarget(t) })
                            }
                        }
                        when (state.target) {
                            AssignTarget.TEAMS -> MultiSelectField(
                                label = "Команды",
                                options = state.teams.map { SelectOption(it.teamId, it.name) },
                                selected = state.selectedTeams,
                                onChange = vm::setTeams,
                                placeholder = if (state.teams.isEmpty() && !state.loadingContext) "Нет активной нагрузки по командам" else "Выберите команды",
                                enabled = state.teams.isNotEmpty(),
                            )
                            AssignTarget.COURSE_VERSION -> {
                                SelectField(
                                    label = "Версия курса",
                                    options = state.versions.map { SelectOption(it.version.id, it.label, it.description) },
                                    selected = state.versionId,
                                    onSelect = vm::setVersion,
                                    placeholder = if (state.versions.isEmpty() && !state.loadingContext) "У навыка нет версий курса" else "Выберите версию",
                                    enabled = state.versions.isNotEmpty(),
                                )
                                Text(
                                    "Ассессмент получат все команды, которым администратор выдал эту версию в «Нагрузке наставников», " +
                                        "в том числе выданные позже.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        SelectField(
                            "Тема",
                            state.topics.map { SelectOption(it.id, "${it.ordinal}. ${it.name}") },
                            state.topicId,
                            vm::selectTopic,
                            placeholder = if (state.topics.isEmpty()) "В навыке нет тем" else "Выберите тему",
                        )
                    }
                }
            }
            item {
                StepCard("2. Описание") {
                    FormField(f.title, { v -> vm.updateForm { it.copy(title = v) } }, "Название ассессмента", required = true, maxLength = 200)
                    FormField(f.description, { v -> vm.updateForm { it.copy(description = v) } }, "Описание",
                        singleLine = false, minLines = 2, maxLength = 2000)
                }
            }
            item {
                StepCard("3. Состав вопросов") {
                    if (state.topicId == null) {
                        Text("Выберите тему. После этого можно точно настроить состав вопросов.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        StatGrid(
                            listOf(
                                "Активных в теме" to counts.total.toString(),
                                "Один вариант" to counts.single.toString(),
                                "Несколько" to counts.multiple.toString(),
                                "Сопоставление" to counts.matching.toString(),
                                "Текстовые" to counts.text.toString(),
                            )
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(f.questionCount, "Всего вопросов", Modifier.weight(1f)) { v -> vm.updateForm { it.copy(questionCount = v) } }
                        NumberField(f.attemptsAllowed, "Попыток", Modifier.weight(1f)) { v -> vm.updateForm { it.copy(attemptsAllowed = v) } }
                    }
                    Text("Фиксированное количество по типам (остальные выбираются случайно):",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(f.singleCount, "Один вариант", Modifier.weight(1f)) { v -> vm.updateForm { it.copy(singleCount = v) } }
                        NumberField(f.multipleCount, "Несколько", Modifier.weight(1f)) { v -> vm.updateForm { it.copy(multipleCount = v) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(f.matchingCount, "Сопоставление", Modifier.weight(1f)) { v -> vm.updateForm { it.copy(matchingCount = v) } }
                        NumberField(f.textCount, "Текстовые", Modifier.weight(1f)) { v -> vm.updateForm { it.copy(textCount = v) } }
                    }
                    val automatic = ((f.questionCount.toIntOrNull() ?: 0) - vm.fixedCount(f)).coerceAtLeast(0)
                    Text("Фиксировано по типам: ${vm.fixedCount(f)}. Остальные случайно: $automatic.",
                        style = MaterialTheme.typography.bodySmall)
                    SwitchRow(
                        "Показывать сотрудникам комментарий ИИ к свободным ответам",
                        f.showAiFeedback,
                        { v -> vm.updateForm { it.copy(showAiFeedback = v) } },
                    )
                }
            }
            item {
                StepCard("4. Назначение") {
                    SelectField(
                        "Статус назначения",
                        AssessmentAssignmentStatus.all.map { SelectOption(it, AssessmentAssignmentStatus.title(it)) },
                        f.status,
                        { s -> if (s != null) vm.updateForm { it.copy(status = s) } },
                    )
                    DateField("Доступен с", f.availableFrom, { d -> vm.updateForm { it.copy(availableFrom = d) } })
                    DateField("Доступен до (включительно)", f.availableUntil, { d -> vm.updateForm { it.copy(availableUntil = d) } })
                }
            }
            state.notice?.let { (tone, text) -> item { Banner(text, tone) } }
            item {
                BusyButton("Создать ассессмент", onClick = vm::create, busy = state.saving, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StepCard(title: String, content: @Composable () -> Unit) {
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(title, Modifier.padding(bottom = 2.dp))
            content()
        }
    }
}

@Composable
private fun NumberField(value: String, label: String, modifier: Modifier, onChange: (String) -> Unit) {
    FormField(value, { onChange(it.filter(Char::isDigit).take(4)) }, label, keyboardType = KeyboardType.Number, modifier = modifier)
}
