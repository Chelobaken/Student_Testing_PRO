package org.santayn.skillcheck.mobile.feature.mentor

import org.santayn.skillcheck.mobile.core.ui.AppFab
import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Topic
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.core.network.ApiException
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.BaseViewModel
import org.santayn.skillcheck.mobile.core.ui.CollectMessages
import org.santayn.skillcheck.mobile.core.ui.ConfirmDialog
import org.santayn.skillcheck.mobile.core.ui.EditorDialog
import org.santayn.skillcheck.mobile.core.ui.EmptyState
import org.santayn.skillcheck.mobile.core.ui.FormField
import org.santayn.skillcheck.mobile.core.ui.LoadingState
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.SearchField
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.data.api.TopicsApi
import org.santayn.skillcheck.mobile.data.model.TopicDto
import org.santayn.skillcheck.mobile.data.model.TopicRequest
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import org.santayn.skillcheck.mobile.navigation.MentorQuestionsRoute
import org.santayn.skillcheck.mobile.navigation.MentorAssessmentCreateRoute
import org.santayn.skillcheck.mobile.navigation.MentorTopicsRoute

/*
 * Темы навыка — views/mentor/TopicLibraryView.vue.
 */

data class TopicForm(
    val id: Int? = null,
    val ordinal: String = "1",
    val name: String = "",
    val description: String = "",
)

data class TopicsUiState(
    val loading: Boolean = false,
    val topics: List<TopicDto> = emptyList(),
    val error: String? = null,
    val form: TopicForm? = null,
    val formError: String? = null,
    val saving: Boolean = false,
    val deleting: TopicDto? = null,
    val deleteBusy: Boolean = false,
)

class TopicsViewModel(
    private val skillId: Int?,
    val skills: MentorSkillsHolder,
    private val topicsApi: TopicsApi,
    private val cache: ContextCache,
) : BaseViewModel() {
    private val _state = MutableStateFlow(TopicsUiState())
    val state = _state.asStateFlow()

    init {
        launchSafe(onError = { toast(it.userMessage()) }) {
            skills.load(preferredSkillId = skillId)
            loadTopics()
        }
    }

    fun selectMembership(id: Int?) {
        skills.select(id)
        launchSafe { loadTopics() }
    }

    fun refresh() = launchSafe { loadTopics() }

    /** Связь восстановилась: догружаем то, что не загрузилось, и обновляем списки. */
    fun reloadAfterReconnect() = launchSafe {
        if (skills.needsLoad) skills.load(preferredSkillId = skillId)
        loadTopics()
    }

    private suspend fun loadTopics() {
        val membershipId = skills.state.value.selectedMembershipId
        if (membershipId == null) {
            _state.update { it.copy(topics = emptyList(), loading = false) }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        try {
            val topics = topicsApi.getAll(skillMembershipId = membershipId)
                .sortedWith(compareBy({ it.ordinal }, { it.id }))
            _state.update { it.copy(loading = false, topics = topics) }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.userMessage()) }
        }
    }

    fun openCreate() {
        val next = (_state.value.topics.maxOfOrNull { it.ordinal } ?: 0) + 1
        _state.update { it.copy(form = TopicForm(ordinal = next.toString()), formError = null) }
    }

    fun openEdit(topic: TopicDto) = _state.update {
        it.copy(form = TopicForm(topic.id, topic.ordinal.toString(), topic.name, topic.description.orEmpty()), formError = null)
    }

    fun updateForm(transform: (TopicForm) -> TopicForm) = _state.update { s -> s.copy(form = s.form?.let(transform)) }

    fun closeForm() = _state.update { it.copy(form = null, formError = null) }

    fun save() {
        val form = _state.value.form ?: return
        val ordinal = form.ordinal.toIntOrNull()
        val error = when {
            form.name.isBlank() -> "Введите название темы."
            ordinal == null || ordinal <= 0 -> "Порядковый номер должен быть целым числом больше нуля."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(formError = error) }
            return
        }
        _state.update { it.copy(saving = true, formError = null) }
        launchSafe(onError = { e ->
            _state.update { it.copy(saving = false, formError = e.userMessage("Не удалось сохранить тему")) }
        }) {
            val membership = skills.ensureSelectedActive()
            val request = TopicRequest(
                skillId = membership.skillId,
                courseArticleId = null,
                skillMembershipId = membership.membershipId,
                ordinal = ordinal!!,
                name = form.name.trim(),
                description = form.description.trim().ifBlank { null },
            )
            if (form.id == null) topicsApi.create(request) else topicsApi.update(form.id, request)
            cache.invalidate()
            _state.update { it.copy(saving = false, form = null) }
            toast(if (form.id == null) "Тема создана" else "Тема сохранена")
            loadTopics()
        }
    }

    fun askDelete(topic: TopicDto?) = _state.update { it.copy(deleting = topic) }

    fun confirmDelete() {
        val topic = _state.value.deleting ?: return
        _state.update { it.copy(deleteBusy = true) }
        launchSafe(onError = { e ->
            _state.update { it.copy(deleteBusy = false, deleting = null) }
            toast(
                if (e is ApiException && (e.isConflict || e.status == 400)) {
                    "Тему нельзя удалить: ${e.message}"
                } else {
                    e.userMessage("Не удалось удалить тему")
                }
            )
        }) {
            topicsApi.remove(topic.id)
            _state.update { it.copy(deleteBusy = false, deleting = null) }
            toast("Тема удалена")
            loadTopics()
        }
    }
}

@Composable
fun TopicsScreen(route: MentorTopicsRoute, role: WorkspaceRole, navigator: AppNavigator) {
    val vm = koinViewModel<TopicsViewModel>(key = "topics-${route.skillId}") { parametersOf(route, role) }
    ReloadOnReconnect { vm.reloadAfterReconnect() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    val picker by vm.skills.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var sortByName by rememberSaveable { mutableStateOf(false) }

    AppScreen(
        title = "Темы навыка",
        onBack = navigator::back,
        floatingActionButton = {
            if (picker.selected != null) {
                AppFab("Тема", onClick = vm::openCreate, accessibilityLabel = "Новая тема")
            }
        },
    ) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item { MentorSkillSelector(picker, vm::selectMembership, vm.skills.isAdmin) }
            if (picker.selected != null) {
                item {
                    SearchField(query, { query = it }, placeholder = "Поиск по названию и описанию")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { sortByName = !sortByName }) {
                            Text(if (sortByName) "Сортировка: по названию" else "Сортировка: по порядку")
                        }
                    }
                }
            }
            when {
                state.loading -> item { LoadingState() }
                state.error != null -> item { EmptyState("Ошибка загрузки", message = state.error) }
                picker.selected != null && state.topics.isEmpty() -> item {
                    EmptyState("Тем пока нет", message = "Создайте первую тему навыка.", icon = Icons.Default.Topic)
                }
            }
            val filtered = state.topics
                .filter {
                    query.isBlank() || it.name.contains(query.trim(), true) ||
                        it.description?.contains(query.trim(), true) == true
                }
                .let { list -> if (sortByName) list.sortedBy { it.name.lowercase() } else list }
            items(filtered, key = { it.id }) { topic ->
                AppCard {
                    Row {
                        StatusChip("№${topic.ordinal}", Tone.PRIMARY)
                    }
                    Text(topic.name, style = MaterialTheme.typography.titleMedium)
                    topic.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            navigator.open(MentorQuestionsRoute(picker.selectedSkillId, topic.id))
                        }) {
                            Icon(Icons.Default.Quiz, null)
                            Text(" Вопросы")
                        }
                        TextButton(onClick = {
                            navigator.open(MentorAssessmentCreateRoute(picker.selectedSkillId, topic.id))
                        }) {
                            Icon(Icons.Default.PlaylistAddCheck, null)
                            Text(" Ассессмент")
                        }
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        IconButton(onClick = { vm.openEdit(topic) }) { Icon(Icons.Default.Edit, "Изменить") }
                        IconButton(onClick = { vm.askDelete(topic) }) { Icon(Icons.Default.Delete, "Удалить") }
                    }
                }
            }
        }
    }

    state.form?.let { form ->
        EditorDialog(
            title = if (form.id == null) "Новая тема" else "Редактирование темы",
            onDismiss = vm::closeForm,
            onSave = vm::save,
            busy = state.saving,
            error = state.formError,
            snapshot = form,
        ) {
            FormField(form.ordinal, { v -> vm.updateForm { it.copy(ordinal = v.filter(Char::isDigit)) } },
                "Порядковый номер", keyboardType = KeyboardType.Number, required = true)
            FormField(form.name, { v -> vm.updateForm { it.copy(name = v) } }, "Название", required = true, maxLength = 200)
            FormField(form.description, { v -> vm.updateForm { it.copy(description = v) } }, "Описание",
                singleLine = false, minLines = 3, maxLength = 2000)
        }
    }

    state.deleting?.let { topic ->
        ConfirmDialog(
            title = "Удалить тему?",
            message = "Тема «${topic.name}» будет удалена. Если к ней привязаны вопросы, сервер может отклонить удаление.",
            confirmText = "Удалить",
            destructive = true,
            busy = state.deleteBusy,
            onConfirm = vm::confirmDelete,
            onDismiss = { vm.askDelete(null) },
        )
    }
}
