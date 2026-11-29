package org.santayn.skillcheck.mobile.feature.admin

import org.santayn.skillcheck.mobile.core.ui.AppFab
import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import org.santayn.skillcheck.mobile.core.ui.RetryBanner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
import org.santayn.skillcheck.mobile.core.ui.LoadState
import org.santayn.skillcheck.mobile.core.ui.LoadStateContent
import org.santayn.skillcheck.mobile.core.ui.LoadingState
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.SearchField
import org.santayn.skillcheck.mobile.core.ui.SectionTitle
import org.santayn.skillcheck.mobile.core.ui.SelectField
import org.santayn.skillcheck.mobile.core.ui.SelectOption
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.data.api.DepartmentsApi
import org.santayn.skillcheck.mobile.data.api.TeamsApi
import org.santayn.skillcheck.mobile.data.api.MembershipsApi
import org.santayn.skillcheck.mobile.data.api.SkillsApi
import org.santayn.skillcheck.mobile.data.api.UsersApi
import org.santayn.skillcheck.mobile.data.model.DepartmentDto
import org.santayn.skillcheck.mobile.data.model.DepartmentRequest
import org.santayn.skillcheck.mobile.data.model.TeamDto
import org.santayn.skillcheck.mobile.data.model.TeamRequest
import org.santayn.skillcheck.mobile.data.model.MembershipDto
import org.santayn.skillcheck.mobile.data.model.MembershipRequest
import org.santayn.skillcheck.mobile.data.model.MembershipStatus
import org.santayn.skillcheck.mobile.data.model.PersonDto
import org.santayn.skillcheck.mobile.data.model.SkillDto
import org.santayn.skillcheck.mobile.data.model.SkillRequest
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.domain.EMPLOYEE_TEAM_ROLE
import org.santayn.skillcheck.mobile.domain.sortedByName
import org.santayn.skillcheck.mobile.navigation.AppNavigator

/*
 * Справочники администратора: views/admin/DepartmentsView.vue, SkillsAdminView.vue, TeamsView.vue,
 * DepartmentSkillsView.vue.
 */

/** Текст ошибки удаления для записей со связями. */
internal fun deleteErrorMessage(e: Throwable, what: String): String =
    if (e is ApiException && (e.isConflict || e.status == 400)) "$what нельзя удалить: ${e.message}" else e.userMessage("Не удалось удалить")

// region Simple dictionary (departments / skills)

/** Универсальная форма справочника: название, код (опционально), описание, команда→департамент. */
data class DictForm(
    val id: Int? = null,
    val name: String = "",
    val code: String = "",
    val description: String = "",
    val departmentId: Int? = null,
)

data class DictUiState<T>(
    val items: LoadState<List<T>> = LoadState.Loading,
    val form: DictForm? = null,
    val formError: String? = null,
    val saving: Boolean = false,
    val deleting: T? = null,
    val deleteBusy: Boolean = false,
)

abstract class DictViewModel<T>(private val cache: ContextCache) : BaseViewModel() {
    protected val _state = MutableStateFlow(DictUiState<T>())
    val state = _state.asStateFlow()

    protected abstract suspend fun fetch(): List<T>
    protected abstract suspend fun persist(form: DictForm)
    protected abstract suspend fun remove(item: T)
    protected abstract fun validate(form: DictForm): String?
    abstract val entityName: String

    private var loaded = false

    /**
     * Первая загрузка вызывается экраном, а не из init: в init базового класса
     * зависимости подклассов ещё не инициализированы.
     */
    fun ensureLoaded() {
        if (loaded) return
        loaded = true
        reload()
    }

    fun reload() = launchSafe { reloadInternal() }

    private suspend fun reloadInternal() {
        if (_state.value.items !is LoadState.Ready) _state.update { it.copy(items = LoadState.Loading) }
        try {
            _state.update { it.copy(items = LoadState.Ready(fetch())) }
        } catch (e: Exception) {
            _state.update { it.copy(items = LoadState.Error(e.userMessage())) }
        }
    }

    fun open(form: DictForm?) = _state.update { it.copy(form = form, formError = null) }
    fun update(transform: (DictForm) -> DictForm) = _state.update { s -> s.copy(form = s.form?.let(transform)) }

    fun save() {
        val form = _state.value.form ?: return
        validate(form)?.let { msg ->
            _state.update { it.copy(formError = msg) }
            return
        }
        _state.update { it.copy(saving = true, formError = null) }
        launchSafe(onError = { e -> _state.update { it.copy(saving = false, formError = e.userMessage()) } }) {
            persist(form)
            cache.invalidate()
            _state.update { it.copy(saving = false, form = null) }
            toast("Сохранено")
            reloadInternal()
        }
    }

    fun askDelete(item: T?) = _state.update { it.copy(deleting = item) }

    fun confirmDelete() {
        val item = _state.value.deleting ?: return
        _state.update { it.copy(deleteBusy = true) }
        launchSafe(onError = { e ->
            _state.update { it.copy(deleteBusy = false, deleting = null) }
            toast(deleteErrorMessage(e, entityName))
        }) {
            remove(item)
            cache.invalidate()
            _state.update { it.copy(deleteBusy = false, deleting = null) }
            toast("Удалено")
            reloadInternal()
        }
    }
}

class DepartmentsViewModel(private val api: DepartmentsApi, cache: ContextCache) : DictViewModel<DepartmentDto>(cache) {
    override val entityName = "Департамент"
    override suspend fun fetch() = api.getAll().sortedByName { it.name }
    override fun validate(form: DictForm) = if (form.name.isBlank()) "Введите название департамента." else null
    override suspend fun persist(form: DictForm) {
        val request = DepartmentRequest(form.name.trim(), form.code.trim().ifBlank { null }, form.description.trim().ifBlank { null })
        if (form.id == null) api.create(request) else api.update(form.id, request)
    }
    override suspend fun remove(item: DepartmentDto) = api.remove(item.id)
}

class SkillsAdminViewModel(private val api: SkillsApi, cache: ContextCache) : DictViewModel<SkillDto>(cache) {
    override val entityName = "Навык"
    override suspend fun fetch() = api.getAll().sortedByName { it.name }
    override fun validate(form: DictForm) = if (form.name.isBlank()) "Введите название навыка." else null
    override suspend fun persist(form: DictForm) {
        val request = SkillRequest(form.name.trim(), form.description.trim().ifBlank { null })
        if (form.id == null) api.create(request) else api.update(form.id, request)
    }
    override suspend fun remove(item: SkillDto) = api.remove(item.id)
}

/**
 * Общий экран справочника: список карточек, поиск, создание/редактирование/удаление.
 */
@Composable
private fun <T> DictionaryScreen(
    title: String,
    vm: DictViewModel<T>,
    navigator: AppNavigator,
    itemKey: (T) -> Int,
    itemTitle: (T) -> String,
    itemSubtitle: (T) -> String?,
    toForm: (T) -> DictForm,
    searchText: (T) -> String,
    showCode: Boolean,
    extraFields: @Composable (DictForm) -> Unit = {},
    itemActions: @Composable (T) -> Unit = {},
    header: @Composable () -> Unit = {},
    extraFilter: (T) -> Boolean = { true },
) {
    CollectMessages(vm)
    androidx.compose.runtime.LaunchedEffect(vm) { vm.ensureLoaded() }
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    AppScreen(
        title = title,
        onBack = navigator::back,
        floatingActionButton = {
            AppFab("Добавить", onClick = { vm.open(DictForm()) })
        },
    ) { padding ->
        LoadStateContent(state.items, onRetry = vm::reload, onRefresh = vm::reload) { items ->
            val filtered = items.filter { extraFilter(it) && (query.isBlank() || searchText(it).contains(query.trim(), true)) }
            ScreenList(contentPadding = screenPadding(padding)) {
                item { header() }
                item { SearchField(query, { query = it }) }
                if (filtered.isEmpty()) item { EmptyState(if (items.isEmpty()) "Записей пока нет" else "Ничего не найдено") }
                items(filtered, key = itemKey) { item ->
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(itemTitle(item), style = MaterialTheme.typography.titleMedium)
                                itemSubtitle(item)?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { vm.open(toForm(item)) }) { Icon(Icons.Default.Edit, "Изменить") }
                            IconButton(onClick = { vm.askDelete(item) }) { Icon(Icons.Default.Delete, "Удалить") }
                        }
                        itemActions(item)
                    }
                }
            }
        }
    }
    state.form?.let { form ->
        EditorDialog(
            title = if (form.id == null) "Новая запись" else "Редактирование",
            onDismiss = { vm.open(null) },
            onSave = vm::save,
            busy = state.saving,
            error = state.formError,
            snapshot = form,
        ) {
            FormField(form.name, { v -> vm.update { it.copy(name = v) } }, "Название", required = true, maxLength = 200)
            if (showCode) FormField(form.code, { v -> vm.update { it.copy(code = v) } }, "Код", maxLength = 50)
            extraFields(form)
            FormField(form.description, { v -> vm.update { it.copy(description = v) } }, "Описание", singleLine = false, minLines = 3)
        }
    }
    state.deleting?.let { item ->
        ConfirmDialog(
            title = "Удалить запись?",
            message = "«${itemTitle(item)}» будет удалено. Если есть связанные данные, сервер отклонит удаление.",
            confirmText = "Удалить",
            destructive = true,
            busy = state.deleteBusy,
            onConfirm = vm::confirmDelete,
            onDismiss = { vm.askDelete(null) },
        )
    }
}

@Composable
fun AdminDepartmentsScreen(navigator: AppNavigator) {
    val vm = koinViewModel<DepartmentsViewModel>()
    DictionaryScreen(
        title = "Департаменты", vm = vm, navigator = navigator,
        itemKey = { it.id }, itemTitle = { it.name },
        itemSubtitle = { listOfNotNull(it.code, it.description).filter { s -> s.isNotBlank() }.joinToString(" · ") },
        toForm = { DictForm(it.id, it.name, it.code.orEmpty(), it.description.orEmpty()) },
        searchText = { "${it.name} ${it.code.orEmpty()} ${it.description.orEmpty()}" },
        showCode = true,
    )
}

@Composable
fun AdminSkillsScreen(navigator: AppNavigator) {
    val vm = koinViewModel<SkillsAdminViewModel>()
    DictionaryScreen(
        title = "Справочник навыков", vm = vm, navigator = navigator,
        itemKey = { it.id }, itemTitle = { it.name }, itemSubtitle = { it.description },
        toForm = { DictForm(it.id, it.name, description = it.description.orEmpty()) },
        searchText = { "${it.name} ${it.description.orEmpty()}" },
        showCode = false,
    )
}

// endregion

// region Teams + members (TeamsView.vue, AdminTeamMembersDrawer.vue)

data class TeamMembersState(
    val team: TeamDto,
    val loading: Boolean = true,
    val memberships: List<MembershipDto> = emptyList(),
    val people: Map<Int, PersonDto> = emptyMap(),
    val employees: List<PersonDto> = emptyList(),
    val busyPersonId: Int? = null,
    val removing: MembershipDto? = null,
    val error: String? = null,
)

class TeamsViewModel(
    private val teams: TeamsApi,
    private val departments: DepartmentsApi,
    private val memberships: MembershipsApi,
    private val users: UsersApi,
    cache: ContextCache,
) : DictViewModel<TeamDto>(cache) {
    override val entityName = "Команда"
    private val _departments = MutableStateFlow<List<DepartmentDto>>(emptyList())
    val departmentList = _departments.asStateFlow()
    private val _members = MutableStateFlow<TeamMembersState?>(null)
    val members = _members.asStateFlow()

    override suspend fun fetch(): List<TeamDto> = coroutineScope {
        val f = async { departments.getAll().sortedByName { it.name } }
        val g = teams.getAll().sortedByName { it.name }
        _departments.value = f.await()
        g
    }

    override fun validate(form: DictForm) = when {
        form.name.isBlank() -> "Введите название команды."
        form.departmentId == null -> "Выберите департамент."
        else -> null
    }

    override suspend fun persist(form: DictForm) {
        val request = TeamRequest(form.name.trim(), form.code.trim().ifBlank { null }, form.departmentId)
        if (form.id == null) teams.create(request) else teams.update(form.id, request)
    }

    override suspend fun remove(item: TeamDto) = teams.remove(item.id)

    fun departmentName(id: Int?) = _departments.value.firstOrNull { it.id == id }?.name

    fun openMembers(team: TeamDto?) {
        _members.value = team?.let { TeamMembersState(it) }
        if (team != null) loadMembers(team.id)
    }

    /** Повтор загрузки состава (кнопка «Повторить» и восстановление связи). */
    fun retryMembers() {
        val state = _members.value ?: return
        if (state.error != null) loadMembers(state.team.id)
    }

    private fun loadMembers(teamId: Int) = launchSafe(onError = { e ->
        _members.update { it?.copy(loading = false, error = e.userMessage()) }
    }) {
        _members.update { it?.copy(loading = true, error = null) }
        coroutineScope {
            val m = async { memberships.getTeamMemberships(teamId = teamId, activeOnly = false) }
            val people = async { users.getPeople() }
            val employees = async { users.getPeople(role = "EMPLOYEE") }
            val list = m.await()
            _members.update {
                it?.copy(
                    loading = false,
                    memberships = list,
                    people = people.await().associateBy { p -> p.id },
                    employees = employees.await().sortedByName { p -> p.fullName },
                )
            }
        }
    }

    fun addEmployee(person: PersonDto) {
        val state = _members.value ?: return
        val paused = state.memberships.firstOrNull {
            it.personId == person.id && it.role == EMPLOYEE_TEAM_ROLE && it.status != MembershipStatus.ACTIVE
        }
        _members.update { it?.copy(busyPersonId = person.id) }
        launchSafe(onError = { e ->
            _members.update { it?.copy(busyPersonId = null) }
            toast(e.userMessage("Не удалось добавить сотрудника"))
        }) {
            if (paused != null) {
                memberships.updateTeamMembershipStatus(paused.id, MembershipStatus.ACTIVE)
            } else {
                memberships.addPersonToTeam(state.team.id, MembershipRequest(person.id, EMPLOYEE_TEAM_ROLE, null))
            }
            _members.update { it?.copy(busyPersonId = null) }
            toast(if (paused != null) "${person.fullName} снова в составе команды" else "${person.fullName} добавлен в команду")
            loadMembers(state.team.id)
        }
    }

    fun askRemove(membership: MembershipDto?) = _members.update { it?.copy(removing = membership) }

    fun confirmRemove() {
        val state = _members.value ?: return
        val membership = state.removing ?: return
        launchSafe(onError = { e ->
            _members.update { it?.copy(removing = null) }
            toast(e.userMessage("Не удалось исключить сотрудника"))
        }) {
            memberships.updateTeamMembershipStatus(membership.id, MembershipStatus.REMOVED)
            _members.update { it?.copy(removing = null) }
            toast("Сотрудник исключён из команды")
            loadMembers(state.team.id)
        }
    }
}

@Composable
fun AdminTeamsScreen(navigator: AppNavigator) {
    val vm = koinViewModel<TeamsViewModel>()
    val departments by vm.departmentList.collectAsState()
    val members by vm.members.collectAsState()
    var departmentFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    DictionaryScreen(
        title = "Команды", vm = vm, navigator = navigator,
        itemKey = { it.id }, itemTitle = { it.name },
        itemSubtitle = { listOfNotNull(it.code, vm.departmentName(it.departmentId)).joinToString(" · ") },
        toForm = { DictForm(it.id, it.name, it.code.orEmpty(), departmentId = it.departmentId) },
        searchText = { "${it.name} ${it.code.orEmpty()} ${vm.departmentName(it.departmentId).orEmpty()}" },
        showCode = true,
        header = {
            SelectField("Департамент", departments.map { SelectOption(it.id, it.name) }, departmentFilter, { departmentFilter = it },
                allowClear = true, placeholder = "Все департаменты")
        },
        extraFields = { form ->
            SelectField("Департамент", departments.map { SelectOption(it.id, it.name) }, form.departmentId,
                { id -> vm.update { it.copy(departmentId = id) } }, required = true)
        },
        extraFilter = { departmentFilter == null || it.departmentId == departmentFilter },
        itemActions = { team ->
            TextButton(onClick = { vm.openMembers(team) }) {
                Icon(Icons.Default.Groups, null)
                Text(" Состав команды")
            }
        },
    )
    members?.let { TeamMembersDialog(it, vm) }
}

@Composable
private fun TeamMembersDialog(state: TeamMembersState, vm: TeamsViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val active = state.memberships.filter { it.role == EMPLOYEE_TEAM_ROLE && it.status == MembershipStatus.ACTIVE && it.removedAtUtc == null }
    val activeIds = active.mapNotNull { it.personId }.toSet()
    EditorDialog(
        title = "Состав: ${state.team.name}",
        onDismiss = { vm.openMembers(null) },
        onSave = { vm.openMembers(null) },
        saveText = "Готово",
    ) {
        if (state.loading) {
            LoadingState()
            return@EditorDialog
        }
        if (state.error != null) {
            ReloadOnReconnect { vm.retryMembers() }
            RetryBanner(state.error, onRetry = vm::retryMembers)
            return@EditorDialog
        }
        SectionTitle("В команде (${active.size})")
        if (active.isEmpty()) Text("В команде пока нет сотрудников.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        active.forEach { m ->
            val person = state.people[m.personId]
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(person?.fullName ?: "Персона #${m.personId}")
                        person?.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    IconButton(onClick = { vm.askRemove(m) }) { Icon(Icons.Default.PersonRemove, "Исключить") }
                }
            }
        }
        SectionTitle("Добавить сотрудника")
        SearchField(query, { query = it }, placeholder = "Поиск по имени или email")
        val available = state.employees.filter { it.id !in activeIds }
            .filter { query.isBlank() || it.fullName.contains(query.trim(), true) || it.email?.contains(query.trim(), true) == true }
        if (available.isEmpty()) Text("Нет доступных сотрудников.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        available.take(50).forEach { person ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(person.fullName)
                        person.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    IconButton(onClick = { vm.addEmployee(person) }, enabled = state.busyPersonId == null) {
                        Icon(Icons.Default.PersonAdd, "Добавить")
                    }
                }
            }
        }
    }
    state.removing?.let { m ->
        ConfirmDialog(
            title = "Исключить из команды?",
            message = "${state.people[m.personId]?.fullName ?: "Сотрудник"} будет исключён. История сохранится.",
            confirmText = "Исключить",
            destructive = true,
            onConfirm = vm::confirmRemove,
            onDismiss = { vm.askRemove(null) },
        )
    }
}

// endregion

// region Department skills (DepartmentSkillsView.vue)

data class DepartmentSkillsState(
    val departments: List<DepartmentDto> = emptyList(),
    val departmentId: Int? = null,
    val allSkills: List<SkillDto> = emptyList(),
    val assigned: List<SkillDto> = emptyList(),
    val loading: Boolean = true,
    val busy: Int? = null,
    val removing: SkillDto? = null,
    val error: String? = null,
)

class DepartmentSkillsViewModel(
    private val departments: DepartmentsApi,
    private val skills: SkillsApi,
    private val cache: ContextCache,
) : BaseViewModel() {
    private val _state = MutableStateFlow(DepartmentSkillsState())
    val state = _state.asStateFlow()

    private val showError: (Throwable) -> Unit = { e -> _state.update { it.copy(loading = false, error = e.userMessage()) } }

    init {
        reload()
    }

    /** Загрузка справочников (если их ещё нет) и навыков департамента; повтор после ошибки и при восстановлении связи. */
    fun reload() {
        launchSafe(onError = showError) {
            if (_state.value.departments.isEmpty()) {
                _state.update { it.copy(loading = true, error = null) }
                coroutineScope {
                    val f = async { departments.getAll().sortedByName { it.name } }
                    val s = async { skills.getAll().sortedByName { it.name } }
                    val list = f.await()
                    _state.update {
                        it.copy(departments = list, allSkills = s.await(), departmentId = it.departmentId ?: list.firstOrNull()?.id, loading = false)
                    }
                }
            }
            loadAssigned()
        }
    }

    fun selectDepartment(id: Int?) {
        _state.update { it.copy(departmentId = id, assigned = emptyList()) }
        launchSafe(onError = showError) { loadAssigned() }
    }

    private suspend fun loadAssigned() {
        val id = _state.value.departmentId ?: return
        _state.update { it.copy(loading = true, error = null) }
        val assigned = departments.getSkills(id).sortedByName { it.name }
        _state.update { if (it.departmentId == id) it.copy(assigned = assigned, loading = false) else it }
    }

    fun add(skill: SkillDto) {
        val departmentId = _state.value.departmentId ?: return
        _state.update { it.copy(busy = skill.id) }
        launchSafe(onError = { e -> _state.update { it.copy(busy = null) }; toast(e.userMessage()) }) {
            departments.addSkill(departmentId, skill.id)
            cache.invalidate()
            _state.update { it.copy(busy = null) }
            toast("«${skill.name}» добавлен")
            loadAssigned()
        }
    }

    fun askRemove(skill: SkillDto?) = _state.update { it.copy(removing = skill) }

    fun confirmRemove() {
        val departmentId = _state.value.departmentId ?: return
        val skill = _state.value.removing ?: return
        launchSafe(onError = { e -> _state.update { it.copy(removing = null) }; toast(deleteErrorMessage(e, "Связь")) }) {
            departments.removeSkill(departmentId, skill.id)
            cache.invalidate()
            _state.update { it.copy(removing = null) }
            toast("«${skill.name}» убран из департамента")
            loadAssigned()
        }
    }
}

@Composable
fun AdminDepartmentSkillsScreen(navigator: AppNavigator) {
    val vm = koinViewModel<DepartmentSkillsViewModel>()
    ReloadOnReconnect { if (vm.state.value.error != null) vm.reload() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    AppScreen(title = "Навыки департаментов", onBack = navigator::back) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item {
                AppCard {
                    SelectField("Департамент", state.departments.map { SelectOption(it.id, it.name) }, state.departmentId, vm::selectDepartment)
                    SearchField(query, { query = it }, placeholder = "Поиск навыка")
                }
            }
            if (state.loading) item { LoadingState() }
            state.error?.let { error -> item { RetryBanner(error, onRetry = vm::reload) } }
            val matches = { s: SkillDto -> query.isBlank() || s.name.contains(query.trim(), true) }
            val assignedIds = state.assigned.map { it.id }.toSet()
            item { SectionTitle("Читаются на департаменте (${state.assigned.size})") }
            if (!state.loading && state.error == null && state.assigned.isEmpty()) item { Text("Навыки не назначены.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(state.assigned.filter(matches), key = { "a${it.id}" }) { skill ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(skill.name, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.askRemove(skill) }) { Icon(Icons.Default.Delete, "Убрать") }
                    }
                }
            }
            item { SectionTitle("Доступные навыки") }
            items(state.allSkills.filter { it.id !in assignedIds && matches(it) }, key = { "s${it.id}" }) { skill ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(skill.name, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.add(skill) }, enabled = state.busy == null) { Icon(Icons.Default.Add, "Добавить") }
                    }
                }
            }
        }
    }
    state.removing?.let { skill ->
        ConfirmDialog(
            title = "Убрать навык?",
            message = "«${skill.name}» больше не будет читаться на департаменте.",
            confirmText = "Убрать",
            destructive = true,
            onConfirm = vm::confirmRemove,
            onDismiss = { vm.askRemove(null) },
        )
    }
}

// endregion
