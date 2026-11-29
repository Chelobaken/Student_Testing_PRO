package org.santayn.skillcheck.mobile.feature.admin

import org.santayn.skillcheck.mobile.core.ui.AppOutlinedButton
import org.santayn.skillcheck.mobile.core.ui.AppButton
import org.santayn.skillcheck.mobile.core.ui.AppFilterChip
import org.santayn.skillcheck.mobile.data.model.ArticleAssignmentDto
import org.santayn.skillcheck.mobile.domain.hidesAllArticles
import org.santayn.skillcheck.mobile.domain.EmployeeArticleSource
import org.santayn.skillcheck.mobile.domain.employeeArticleSource
import org.santayn.skillcheck.mobile.data.api.ArticlesApi
import org.santayn.skillcheck.mobile.core.ui.AppFab
import org.santayn.skillcheck.mobile.core.ui.RetryBanner
import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.santayn.skillcheck.mobile.core.network.ApiException
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.Banner
import org.santayn.skillcheck.mobile.core.ui.BaseViewModel
import org.santayn.skillcheck.mobile.core.ui.CollectMessages
import org.santayn.skillcheck.mobile.core.ui.ConfirmDialog
import org.santayn.skillcheck.mobile.core.ui.EditorDialog
import org.santayn.skillcheck.mobile.core.ui.EmptyState
import org.santayn.skillcheck.mobile.core.ui.FormField
import org.santayn.skillcheck.mobile.core.ui.LoadingState
import org.santayn.skillcheck.mobile.core.ui.MultiSelectField
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.SearchField
import org.santayn.skillcheck.mobile.core.ui.SectionTitle
import org.santayn.skillcheck.mobile.core.ui.SelectField
import org.santayn.skillcheck.mobile.core.ui.SelectOption
import org.santayn.skillcheck.mobile.core.ui.StatGrid
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.core.util.formatNumber
import org.santayn.skillcheck.mobile.core.util.nowInstant
import org.santayn.skillcheck.mobile.data.api.CoursesApi
import org.santayn.skillcheck.mobile.data.api.DepartmentsApi
import org.santayn.skillcheck.mobile.data.api.TeamsApi
import org.santayn.skillcheck.mobile.data.api.MembershipsApi
import org.santayn.skillcheck.mobile.data.api.SkillsApi
import org.santayn.skillcheck.mobile.data.api.MentoringApi
import org.santayn.skillcheck.mobile.data.api.UsersApi
import org.santayn.skillcheck.mobile.data.model.CourseVersionDto
import org.santayn.skillcheck.mobile.data.model.DepartmentDto
import org.santayn.skillcheck.mobile.data.model.TeamDto
import org.santayn.skillcheck.mobile.data.model.LoadTypeDto
import org.santayn.skillcheck.mobile.data.model.LoadTypeRequest
import org.santayn.skillcheck.mobile.data.model.MembershipDto
import org.santayn.skillcheck.mobile.data.model.MembershipRequest
import org.santayn.skillcheck.mobile.data.model.MembershipStatus
import org.santayn.skillcheck.mobile.data.model.MembershipUpdateRequest
import org.santayn.skillcheck.mobile.data.model.PersonDto
import org.santayn.skillcheck.mobile.data.model.SkillDto
import org.santayn.skillcheck.mobile.data.model.MentoringAssignmentDto
import org.santayn.skillcheck.mobile.data.model.MentoringAssignmentRequest
import org.santayn.skillcheck.mobile.data.model.MentoringAssignmentStatus
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.domain.MENTOR_SKILL_ROLE
import org.santayn.skillcheck.mobile.domain.isAssignableMentorMembership
import org.santayn.skillcheck.mobile.domain.sortedByName
import org.santayn.skillcheck.mobile.navigation.AppNavigator

// region Mentor skills (views/admin/MentorSkillsView.vue)

data class MentorSkillsState(
    val loading: Boolean = true,
    val mentors: List<PersonDto> = emptyList(),
    val skills: List<SkillDto> = emptyList(),
    val mentorId: Int? = null,
    val memberships: List<MembershipDto> = emptyList(),
    val busySkillId: Int? = null,
    val adding: SkillDto? = null,
    val removing: MembershipDto? = null,
    val error: String? = null,
)

class MentorSkillsViewModel(
    private val users: UsersApi,
    private val skillsApi: SkillsApi,
    private val memberships: MembershipsApi,
    private val cache: ContextCache,
) : BaseViewModel() {
    private val _state = MutableStateFlow(MentorSkillsState())
    val state = _state.asStateFlow()

    private val showError: (Throwable) -> Unit = { e -> _state.update { it.copy(loading = false, error = e.userMessage()) } }

    init {
        loadReference()
    }

    /** Справочники наставников и навыков. */
    fun loadReference() {
        launchSafe(onError = showError) {
            _state.update { it.copy(loading = true, error = null) }
            coroutineScope {
                val t = async { users.getPeople(role = "MENTOR").sortedByName { it.fullName } }
                val s = async { skillsApi.getAll().sortedByName { it.name } }
                _state.update { it.copy(loading = false, mentors = t.await(), skills = s.await()) }
            }
            loadMemberships()
        }
    }

    /** Повтор после ошибки (кнопка «Повторить» и восстановление связи). */
    fun retry() {
        if (_state.value.mentors.isEmpty()) loadReference() else launchSafe(onError = showError) { loadMemberships() }
    }

    fun selectMentor(id: Int?) {
        _state.update { it.copy(mentorId = id, memberships = emptyList()) }
        launchSafe(onError = showError) { loadMemberships() }
    }

    private suspend fun loadMemberships() {
        val personId = _state.value.mentorId ?: return
        _state.update { it.copy(loading = true, error = null) }
        val list = memberships.getSkillMemberships(personId = personId, activeOnly = false)
            .filter { it.role == MENTOR_SKILL_ROLE }
        _state.update { if (it.mentorId == personId) it.copy(loading = false, memberships = list) else it }
    }

    fun askAdd(skill: SkillDto?) = _state.update { it.copy(adding = skill) }

    /** utils/mentorSkillAssignment.js: восстановить приостановленное или создать новое назначение. */
    fun confirmAdd(notes: String) {
        val personId = _state.value.mentorId ?: return
        val skill = _state.value.adding ?: return
        val paused = _state.value.memberships.firstOrNull { it.skillId == skill.id && it.status != MembershipStatus.ACTIVE }
        _state.update { it.copy(adding = null, busySkillId = skill.id) }
        launchSafe(onError = { e -> _state.update { it.copy(busySkillId = null) }; toast(e.userMessage()) }) {
            val note = notes.trim().ifBlank { null }
            if (paused != null) {
                memberships.updateSkillMembership(paused.id, MembershipUpdateRequest(MembershipStatus.ACTIVE, note ?: paused.notes))
            } else {
                memberships.addPersonToSkill(skill.id, MembershipRequest(personId, MENTOR_SKILL_ROLE, note))
            }
            cache.invalidate()
            _state.update { it.copy(busySkillId = null) }
            toast(if (paused != null) "Назначение «${skill.name}» восстановлено" else "«${skill.name}» назначен наставнику")
            loadMemberships()
        }
    }

    fun askRemove(m: MembershipDto?) = _state.update { it.copy(removing = m) }

    fun confirmRemove() {
        val m = _state.value.removing ?: return
        launchSafe(onError = { e -> _state.update { it.copy(removing = null) }; toast(e.userMessage()) }) {
            memberships.updateSkillMembershipStatus(m.id, MembershipStatus.REMOVED)
            cache.invalidate()
            _state.update { it.copy(removing = null) }
            toast("Назначение снято. История сохранена — его можно восстановить.")
            loadMemberships()
        }
    }
}

@Composable
fun AdminMentorSkillsScreen(navigator: AppNavigator) {
    val vm = koinViewModel<MentorSkillsViewModel>()
    ReloadOnReconnect { if (vm.state.value.error != null) vm.retry() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    AppScreen(title = "Наставники и навыки", onBack = navigator::back) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item {
                AppCard {
                    SelectField(
                        "Наставник",
                        state.mentors.map { SelectOption(it.id, it.fullName, it.email) },
                        state.mentorId,
                        vm::selectMentor,
                        placeholder = "Выберите наставника",
                        searchable = true,
                    )
                }
            }
            if (state.loading) item { LoadingState() }
            state.error?.let { error -> item { RetryBanner(error, onRetry = vm::retry) } }
            if (state.mentorId != null && !state.loading && state.error == null) {
                val skillName = { id: Int? -> state.skills.firstOrNull { it.id == id }?.name ?: "Навык #$id" }
                val active = state.memberships.filter { it.isAssignableMentorMembership() }
                val inactive = state.memberships.filter { !it.isAssignableMentorMembership() }
                val activeSkillIds = active.mapNotNull { it.skillId }.toSet()
                item { SectionTitle("Назначенные навыки (${active.size})") }
                if (active.isEmpty()) item { Text("Навыки не назначены.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(active, key = { "m${it.id}" }) { m ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(skillName(m.skillId), style = MaterialTheme.typography.titleSmall)
                                m.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                            IconButton(onClick = { vm.askRemove(m) }) { Icon(Icons.Default.Delete, "Снять") }
                        }
                    }
                }
                if (inactive.isNotEmpty()) {
                    item { SectionTitle("История (снятые и приостановленные)") }
                    items(inactive, key = { "h${it.id}" }) { m ->
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(skillName(m.skillId))
                                    StatusChip(MembershipStatus.title(m.status), Tone.WARNING)
                                }
                                if (m.skillId !in activeSkillIds) {
                                    val skill = state.skills.firstOrNull { it.id == m.skillId }
                                    if (skill != null) {
                                        IconButton(onClick = { vm.askAdd(skill) }) { Icon(Icons.Default.Restore, "Восстановить") }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    SectionTitle("Доступные навыки")
                    SearchField(query, { query = it }, placeholder = "Поиск навыка")
                }
                items(
                    state.skills.filter { it.id !in activeSkillIds && (query.isBlank() || it.name.contains(query.trim(), true)) },
                    key = { "s${it.id}" },
                ) { skill ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(skill.name, modifier = Modifier.weight(1f))
                            IconButton(onClick = { vm.askAdd(skill) }, enabled = state.busySkillId == null) {
                                Icon(Icons.Default.Add, "Назначить")
                            }
                        }
                    }
                }
            }
        }
    }
    state.adding?.let { skill ->
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { vm.askAdd(null) },
            title = { Text("Назначить «${skill.name}»?") },
            text = { FormField(notes, { notes = it }, "Примечание (необязательно)", singleLine = false, minLines = 2) },
            confirmButton = { AppButton("Назначить", onClick = { vm.confirmAdd(notes) }) },
            dismissButton = { AppOutlinedButton("Отмена", onClick = { vm.askAdd(null) }) },
        )
    }
    state.removing?.let {
        ConfirmDialog(
            title = "Снять назначение?",
            message = "Наставник больше не будет вести этот навык. История сохранится, назначение можно восстановить.",
            confirmText = "Снять",
            destructive = true,
            onConfirm = vm::confirmRemove,
            onDismiss = { vm.askRemove(null) },
        )
    }
}

// endregion

// region Mentoring assignments (views/admin/MentoringAssignmentsView.vue)

data class PeriodContext(val planYear: Int, val period: Int, val level: Int)

data class AssignmentForm(
    val id: Int? = null,
    val skillId: Int? = null,
    val membershipId: Int? = null,
    val loadTypeId: Int? = null,
    val teamIds: Set<Int> = emptySet(),
    val hoursPerWeek: String = "2",
    val planYear: String = "",
    val period: Int = 1,
    val level: String = "1",
    val courseVersionId: Int? = null,
    val status: Int = MentoringAssignmentStatus.ACTIVE,
    val notes: String = "",
)

data class MentoringState(
    val loading: Boolean = true,
    val departments: List<DepartmentDto> = emptyList(),
    val departmentId: Int? = null,
    val period: PeriodContext,
    val departmentSkills: List<SkillDto> = emptyList(),
    val teams: List<TeamDto> = emptyList(),
    val loadTypes: List<LoadTypeDto> = emptyList(),
    val people: Map<Int, PersonDto> = emptyMap(),
    val skillMemberships: List<MembershipDto> = emptyList(),
    val assignments: List<MentoringAssignmentDto> = emptyList(),
    val form: AssignmentForm? = null,
    val versions: List<CourseVersionDto> = emptyList(),
    /** Название шаблона курса для каждой версии и число статей в версии (null — не удалось узнать). */
    val versionTemplates: Map<Int, String> = emptyMap(),
    val versionArticles: Map<Int, Int?> = emptyMap(),
    /** Назначения статей редактируемой нагрузки: если есть активные, версия курса на статье сотрудников не влияет. */
    val formArticleAssignments: List<ArticleAssignmentDto> = emptyList(),
    val formError: String? = null,
    val saving: Boolean = false,
    val loadTypesOpen: Boolean = false,
    val loadTypeForm: Pair<Int?, Pair<String, String>>? = null,
    val error: String? = null,
)

class MentoringAssignmentsViewModel(
    private val departments: DepartmentsApi,
    private val teamsApi: TeamsApi,
    private val mentoring: MentoringApi,
    private val memberships: MembershipsApi,
    private val users: UsersApi,
    private val courses: CoursesApi,
    private val articles: ArticlesApi,
    private val cache: ContextCache,
) : BaseViewModel() {
    private val _state = MutableStateFlow(MentoringState(period = defaultPeriod()))
    val state = _state.asStateFlow()

    private fun defaultPeriod(): PeriodContext {
        val now = nowInstant().toLocalDateTime(TimeZone.currentSystemDefault())
        val year = if (now.month.ordinal + 1 >= 8) now.year else now.year - 1
        val period = if (now.month.ordinal + 1 in 2..7) 2 else 1
        return PeriodContext(year, period, 1)
    }

    private val showError: (Throwable) -> Unit = { e -> _state.update { it.copy(loading = false, error = e.userMessage()) } }

    init {
        loadAll()
    }

    /** Справочники, затем данные департамента. */
    private fun loadAll() {
        launchSafe(onError = showError) {
            _state.update { it.copy(loading = true, error = null) }
            coroutineScope {
                val f = async { departments.getAll().sortedByName { it.name } }
                val types = async { mentoring.getLoadTypes() }
                val people = async { users.getPeople() }
                val sm = async { memberships.getSkillMemberships(activeOnly = true) }
                val list = f.await()
                _state.update {
                    it.copy(
                        departments = list,
                        departmentId = it.departmentId ?: list.firstOrNull()?.id,
                        loadTypes = types.await().sortedByName { t -> t.name },
                        people = people.await().associateBy { p -> p.id },
                        skillMemberships = sm.await().filter { m -> m.role == MENTOR_SKILL_ROLE },
                    )
                }
                loadDepartment()
            }
        }
    }

    fun selectDepartment(id: Int?) {
        _state.update { it.copy(departmentId = id) }
        launchSafe(onError = showError) { loadDepartment() }
    }

    fun setPeriod(period: PeriodContext) {
        _state.update { it.copy(period = period) }
        launchSafe(onError = showError) { loadAssignments() }
    }

    private suspend fun loadDepartment() = coroutineScope {
        val departmentId = _state.value.departmentId ?: run {
            _state.update { it.copy(loading = false) }
            return@coroutineScope
        }
        _state.update { it.copy(loading = true, error = null) }
        val skills = async { departments.getSkills(departmentId).sortedByName { it.name } }
        val teams = async { teamsApi.getAll(departmentId).sortedByName { it.name } }
        _state.update { it.copy(departmentSkills = skills.await(), teams = teams.await()) }
        loadAssignments()
    }

    private suspend fun loadAssignments() {
        val s = _state.value
        val departmentId = s.departmentId ?: return
        _state.update { it.copy(loading = true, error = null) }
        val list = mentoring.getAssignments(
            departmentId = departmentId,
            planYear = s.period.planYear,
            period = s.period.period,
            level = s.period.level,
        )
        _state.update { it.copy(loading = false, assignments = list) }
    }

    fun reload() {
        if (_state.value.departments.isEmpty()) loadAll() else launchSafe(onError = showError) { loadDepartment() }
    }

    fun membership(id: Int?) = _state.value.skillMemberships.firstOrNull { it.id == id }

    fun mentorName(membershipId: Int?): String {
        val m = membership(membershipId) ?: return "Назначение #$membershipId"
        return _state.value.people[m.personId]?.fullName ?: "Наставник #${m.personId}"
    }

    fun skillName(membershipId: Int?): String {
        val skillId = membership(membershipId)?.skillId
        return _state.value.departmentSkills.firstOrNull { it.id == skillId }?.name ?: "Навык #${skillId ?: "?"}"
    }

    fun teamName(id: Int?) = _state.value.teams.firstOrNull { it.id == id }?.name ?: "Команда #$id"

    // region editor

    fun openCreate() {
        val p = _state.value.period
        _state.update {
            it.copy(
                form = AssignmentForm(planYear = p.planYear.toString(), period = p.period, level = p.level.toString()),
                formError = null,
                versions = emptyList(),
                formArticleAssignments = emptyList(),
            )
        }
    }

    fun openEdit(a: MentoringAssignmentDto) {
        val skillId = membership(a.skillMembershipId)?.skillId
        _state.update {
            it.copy(
                form = AssignmentForm(
                    id = a.id, skillId = skillId, membershipId = a.skillMembershipId, loadTypeId = a.loadTypeId,
                    teamIds = setOfNotNull(a.teamId), hoursPerWeek = formatNumber(a.hoursPerWeek ?: 0.0),
                    planYear = a.planYear.toString(), period = a.period,
                    level = a.level?.toString().orEmpty(), courseVersionId = a.courseVersionId,
                    status = a.status, notes = a.notes.orEmpty(),
                ),
                formError = null,
                formArticleAssignments = emptyList(),
            )
        }
        skillId?.let { loadVersions(it) }
        launchSafe(onError = {}) {
            val items = mentoring.getArticleAssignments(a.id)
            _state.update { if (it.form?.id == a.id) it.copy(formArticleAssignments = items) else it }
        }
    }

    fun updateForm(transform: (AssignmentForm) -> AssignmentForm) {
        val before = _state.value.form?.skillId
        _state.update { s -> s.copy(form = s.form?.let(transform)) }
        val after = _state.value.form?.skillId
        if (after != before) {
            _state.update { s -> s.copy(form = s.form?.copy(membershipId = null, courseVersionId = null), versions = emptyList()) }
            after?.let { loadVersions(it) }
        }
    }

    private fun loadVersions(skillId: Int) = launchSafe {
        val byTemplate = courses.getTemplates(skillId).map { t -> async { t to courses.getVersions(t.id) } }.awaitAll()
        val versions = byTemplate.flatMap { it.second }
        val templates = byTemplate.flatMap { (t, list) -> list.map { it.id to t.name } }.toMap()
        _state.update { it.copy(versions = versions, versionTemplates = templates) }
        // Пустая версия «закрывает» сотрудникам статьи навыка — число статей показываем рядом с выбором.
        val counts = versions.map { v ->
            async { v.id to runCatching { articles.getAll(courseVersionId = v.id).size }.getOrNull() }
        }.awaitAll().toMap()
        _state.update { it.copy(versionArticles = counts) }
    }

    fun closeForm() = _state.update { it.copy(form = null, formError = null) }

    fun save() {
        val form = _state.value.form ?: return
        val hours = form.hoursPerWeek.replace(',', '.').toDoubleOrNull()
        val year = form.planYear.toIntOrNull()
        val error = when {
            form.skillId == null -> "Выберите навык."
            form.membershipId == null -> "Выберите наставника."
            form.loadTypeId == null -> "Выберите тип нагрузки."
            form.teamIds.isEmpty() -> "Выберите команду."
            hours == null || hours < 0 -> "Часы в неделю должны быть числом не меньше нуля."
            year == null || year < 2000 -> "Укажите плановый год."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(formError = error) }
            return
        }
        _state.update { it.copy(saving = true, formError = null) }
        launchSafe(onError = { e -> _state.update { it.copy(saving = false, formError = e.userMessage()) } }) {
            val fresh = memberships.getSkillMembership(form.membershipId!!)
            if (form.status in listOf(MentoringAssignmentStatus.ACTIVE, MentoringAssignmentStatus.DRAFT) && !fresh.isAssignableMentorMembership()) {
                error("Назначение наставника на навык больше не активно.")
            }
            // Привязываем тип нагрузки к назначению наставника (если уже привязан — сервер вернёт конфликт).
            try {
                mentoring.addLoadTypeToSkillMembership(form.membershipId, form.loadTypeId!!)
            } catch (e: ApiException) {
                if (!e.isConflict && e.status != 400) throw e
            }
            fun request(teamId: Int) = MentoringAssignmentRequest(
                skillMembershipId = form.membershipId,
                teamId = teamId,
                loadTypeId = form.loadTypeId,
                courseVersionId = form.courseVersionId,
                period = form.period,
                level = form.level.toIntOrNull(),
                planYear = year!!,
                hoursPerWeek = hours,
                status = form.status,
                notes = form.notes.trim().ifBlank { null },
            )
            if (form.id == null) {
                form.teamIds.forEach { mentoring.createAssignment(request(it)) }
            } else {
                mentoring.updateAssignment(form.id, request(form.teamIds.first()))
            }
            cache.invalidate()
            _state.update { it.copy(saving = false, form = null) }
            toast("Нагрузка сохранена")
            loadAssignments()
        }
    }

    // endregion

    // region load types

    fun openLoadTypes(open: Boolean) = _state.update { it.copy(loadTypesOpen = open, loadTypeForm = null) }
    fun editLoadType(type: LoadTypeDto?) = _state.update {
        it.copy(loadTypeForm = (type?.id) to ((type?.name ?: "") to (type?.description ?: "")))
    }
    fun updateLoadTypeForm(name: String, description: String) =
        _state.update { s -> s.copy(loadTypeForm = s.loadTypeForm?.let { it.first to (name to description) }) }

    fun saveLoadType() {
        val (id, values) = _state.value.loadTypeForm ?: return
        val (name, description) = values
        if (name.isBlank()) {
            toast("Введите название типа нагрузки")
            return
        }
        launchSafe {
            val request = LoadTypeRequest(name.trim(), description.trim().ifBlank { null })
            if (id == null) mentoring.createLoadType(request) else mentoring.updateLoadType(id, request)
            val types = mentoring.getLoadTypes().sortedByName { it.name }
            _state.update { it.copy(loadTypes = types, loadTypeForm = null) }
            toast("Тип нагрузки сохранён")
        }
    }

    // endregion
}

@Composable
fun AdminMentoringScreen(navigator: AppNavigator) {
    val vm = koinViewModel<MentoringAssignmentsViewModel>()
    ReloadOnReconnect { vm.reload() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    val p = state.period

    AppScreen(
        title = "Нагрузка наставников",
        onBack = navigator::back,
        actions = { IconButton(onClick = { vm.openLoadTypes(true) }) { Icon(Icons.Default.Tune, "Типы нагрузки") } },
        floatingActionButton = {
            if (state.departmentId != null) {
                AppFab("Назначение", onClick = vm::openCreate, accessibilityLabel = "Новое назначение")
            }
        },
    ) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item {
                AppCard {
                    SelectField("Департамент", state.departments.map { SelectOption(it.id, it.name) }, state.departmentId, vm::selectDepartment)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectField("Плановый год", (p.planYear - 3..p.planYear + 2).map { SelectOption(it, "$it/${it + 1}") },
                            p.planYear, { y -> if (y != null) vm.setPeriod(p.copy(planYear = y)) }, Modifier.weight(1f))
                        SelectField("Курс", (1..6).map { SelectOption(it, "$it курс") }, p.level,
                            { c -> if (c != null) vm.setPeriod(p.copy(level = c)) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppFilterChip(p.period == 1, { vm.setPeriod(p.copy(period = 1)) }, "1 период")
                        AppFilterChip(p.period == 2, { vm.setPeriod(p.copy(period = 2)) }, "2 период")
                    }
                }
            }
            val filtered = state.assignments.filter { a ->
                (statusFilter == null || a.status == statusFilter) &&
                    (query.isBlank() || listOf(vm.skillName(a.skillMembershipId), vm.mentorName(a.skillMembershipId), vm.teamName(a.teamId))
                        .any { it.contains(query.trim(), true) })
            }
            item {
                StatGrid(
                    listOf(
                        "Назначений" to state.assignments.size.toString(),
                        "Активных" to state.assignments.count { it.status == MentoringAssignmentStatus.ACTIVE }.toString(),
                        "Наставников" to state.assignments.mapNotNull { vm.membership(it.skillMembershipId)?.personId }.distinct().size.toString(),
                        "Часов в неделю" to formatNumber(state.assignments.filter { it.status == MentoringAssignmentStatus.ACTIVE }
                            .sumOf { it.hoursPerWeek ?: 0.0 }),
                    )
                )
            }
            item {
                SearchField(query, { query = it }, placeholder = "Навык, наставник, команда")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppFilterChip(statusFilter == null, { statusFilter = null }, "Все")
                    MentoringAssignmentStatus.all.forEach { s ->
                        AppFilterChip(statusFilter == s, { statusFilter = s }, MentoringAssignmentStatus.title(s))
                    }
                }
            }
            if (state.loading) item { LoadingState() }
            state.error?.let { error -> item { RetryBanner(error, onRetry = vm::reload) } }
            if (!state.loading && state.error == null && filtered.isEmpty()) {
                item { EmptyState("Нагрузки нет", message = "Для выбранного периода назначений не найдено.", icon = Icons.Default.Work) }
            }
            items(filtered, key = { it.id }) { a ->
                AppCard(onClick = { vm.openEdit(a) }) {
                    Text(vm.skillName(a.skillMembershipId), style = MaterialTheme.typography.titleMedium)
                    Text("${vm.mentorName(a.skillMembershipId)} · ${vm.teamName(a.teamId)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusChip(MentoringAssignmentStatus.title(a.status), if (a.status == MentoringAssignmentStatus.ACTIVE) Tone.SUCCESS else Tone.NEUTRAL)
                        state.loadTypes.firstOrNull { it.id == a.loadTypeId }?.let { StatusChip(it.name, Tone.INFO) }
                        a.hoursPerWeek?.let { StatusChip("${formatNumber(it)} ч/нед") }
                    }
                }
            }
        }
    }

    state.form?.let { form -> AssignmentEditor(form, state, vm) }
    if (state.loadTypesOpen) LoadTypesDialog(state, vm)
}

@Composable
private fun AssignmentEditor(form: AssignmentForm, state: MentoringState, vm: MentoringAssignmentsViewModel) {
    val mentors = state.skillMemberships.filter { it.skillId == form.skillId && it.isAssignableMentorMembership() }
    EditorDialog(
        title = if (form.id == null) "Новое назначение" else "Назначение #${form.id}",
        onDismiss = vm::closeForm,
        onSave = vm::save,
        busy = state.saving,
        error = state.formError,
        snapshot = form,
    ) {
        SelectField("Навык", state.departmentSkills.map { SelectOption(it.id, it.name) }, form.skillId,
            { id -> vm.updateForm { it.copy(skillId = id) } }, required = true)
        SelectField(
            "Наставник",
            mentors.map { SelectOption(it.id, state.people[it.personId]?.fullName ?: "Наставник #${it.personId}") },
            form.membershipId,
            { id -> vm.updateForm { it.copy(membershipId = id) } },
            required = true,
            enabled = form.skillId != null,
            placeholder = if (form.skillId != null && mentors.isEmpty()) "Нет наставников навыка" else "Выберите наставника",
        )
        SelectField("Тип нагрузки", state.loadTypes.map { SelectOption(it.id, it.name) }, form.loadTypeId,
            { id -> vm.updateForm { it.copy(loadTypeId = id) } }, required = true)
        if (form.id == null) {
            MultiSelectField("Команды", state.teams.map { SelectOption(it.id, it.name) }, form.teamIds,
                { ids -> vm.updateForm { it.copy(teamIds = ids) } })
        } else {
            SelectField("Команда", state.teams.map { SelectOption(it.id, it.name) }, form.teamIds.firstOrNull(),
                { id -> vm.updateForm { it.copy(teamIds = setOfNotNull(id)) } })
        }
        FormField(form.hoursPerWeek, { v -> vm.updateForm { it.copy(hoursPerWeek = v) } }, "Часов в неделю", keyboardType = KeyboardType.Decimal)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormField(form.planYear, { v -> vm.updateForm { it.copy(planYear = v.filter(Char::isDigit).take(4)) } }, "Плановый год",
                keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            FormField(form.level, { v -> vm.updateForm { it.copy(level = v.filter(Char::isDigit).take(1)) } }, "Курс",
                keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppFilterChip(form.period == 1, { vm.updateForm { it.copy(period = 1) } }, "1 период")
            AppFilterChip(form.period == 2, { vm.updateForm { it.copy(period = 2) } }, "2 период")
        }
        SelectField(
            "Версия курса",
            state.versions.map { v ->
                val articles = state.versionArticles[v.id]?.let { "статей: $it" } ?: "статьи: —"
                SelectOption(
                    v.id,
                    listOfNotNull(state.versionTemplates[v.id], "v${v.versionNumber}").joinToString(" · "),
                    "${v.title} · ${if (v.published) "опубликована" else "черновик"} · $articles",
                )
            },
            form.courseVersionId,
            { id -> vm.updateForm { it.copy(courseVersionId = id) } },
            allowClear = true,
            placeholder = "Не выбрана — сотрудники видят статьи навыка",
        )
        form.courseVersionId?.let { id ->
            val source = employeeArticleSource(id, state.formArticleAssignments, state.versionArticles[id], nowInstant())
            when {
                source is EmployeeArticleSource.Assigned -> Text(
                    "У нагрузки отдельно назначены статьи (${source.count}) — сотрудники видят только их, версия курса " +
                        "влияет на ассессменты, назначенные на версию.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                source.hidesAllArticles -> Banner(
                    "В этой версии нет статей. Пока наставник не добавит статьи в версию, сотрудники команд " +
                        "не увидят статей навыка: при выбранной версии показываются только её статьи.",
                    Tone.WARNING,
                )
                else -> Text(
                    "Сотрудники команд увидят статьи этой версии и ассессменты, назначенные на неё.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SelectField("Статус", MentoringAssignmentStatus.all.map { SelectOption(it, MentoringAssignmentStatus.title(it)) }, form.status,
            { s -> if (s != null) vm.updateForm { it.copy(status = s) } })
        FormField(form.notes, { v -> vm.updateForm { it.copy(notes = v) } }, "Примечание", singleLine = false, minLines = 2)
    }
}

@Composable
private fun LoadTypesDialog(state: MentoringState, vm: MentoringAssignmentsViewModel) {
    EditorDialog(
        title = "Типы нагрузки",
        onDismiss = { vm.openLoadTypes(false) },
        onSave = { vm.openLoadTypes(false) },
        saveText = "Готово",
    ) {
        state.loadTypes.forEach { type ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(type.name, style = MaterialTheme.typography.titleSmall)
                        type.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    IconButton(onClick = { vm.editLoadType(type) }) { Icon(Icons.Default.Edit, "Изменить") }
                }
            }
        }
        TextButton(onClick = { vm.editLoadType(null) }) { Text("+ Новый тип нагрузки") }
        state.loadTypeForm?.let { (id, values) ->
            AppCard {
                Text(if (id == null) "Новый тип" else "Редактирование", style = MaterialTheme.typography.titleSmall)
                FormField(values.first, { vm.updateLoadTypeForm(it, values.second) }, "Название", required = true)
                FormField(values.second, { vm.updateLoadTypeForm(values.first, it) }, "Описание", singleLine = false)
                Row {
                    TextButton(onClick = vm::saveLoadType) { Text("Сохранить") }
                    TextButton(onClick = { vm.openLoadTypes(true) }) { Text("Отмена") }
                }
            }
        }
        if (state.loadTypes.isEmpty()) Banner("Типов нагрузки пока нет.", Tone.INFO)
    }
}

// endregion
