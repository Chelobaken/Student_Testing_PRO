package org.santayn.skillcheck.mobile.feature.mentor

import org.santayn.skillcheck.mobile.core.ui.AppFilterChip
import org.santayn.skillcheck.mobile.core.ui.AppFab
import org.santayn.skillcheck.mobile.core.ui.AppOutlinedButton
import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.core.files.openWithDefaultApp
import org.santayn.skillcheck.mobile.core.files.saveToCache
import org.santayn.skillcheck.mobile.core.files.toUploadFile
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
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
import org.santayn.skillcheck.mobile.data.api.CoursesApi
import org.santayn.skillcheck.mobile.data.model.CourseVersionDto
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.SwitchRow
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.data.api.ArticlesApi
import org.santayn.skillcheck.mobile.data.api.AssessmentsApi
import org.santayn.skillcheck.mobile.data.model.ArticleDto
import org.santayn.skillcheck.mobile.data.model.ArticleMaterialDto
import org.santayn.skillcheck.mobile.data.model.ArticleRequest
import org.santayn.skillcheck.mobile.data.model.AssessmentDto
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.feature.learning.MaterialRow
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import org.santayn.skillcheck.mobile.navigation.MentorArticlesRoute
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.TextButton
import io.github.vinceglb.filekit.dialogs.compose.rememberCameraPickerLauncher
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.santayn.skillcheck.mobile.core.network.UploadFile
import org.santayn.skillcheck.mobile.core.platform.rememberDocumentScanner
import org.santayn.skillcheck.mobile.core.ui.AppButton
import org.santayn.skillcheck.mobile.core.ui.CheckRow
import org.santayn.skillcheck.mobile.core.ui.MarkdownView
import org.santayn.skillcheck.mobile.data.api.AiApi
import org.santayn.skillcheck.mobile.domain.AiFeatures

/*
 * Статьи наставника — views/mentor/ArticleManagementView.vue, components/mentor/ArticleEditorDrawer.vue,
 * composables/articles.
 */

data class ArticleForm(
    val id: Int? = null,
    val title: String = "",
    val description: String = "",
    val publicVisible: Boolean = false,
    val assessmentIds: Set<Int> = emptySet(),
    val pendingFiles: List<PlatformFile> = emptyList(),
    /** Распознанные сканы, которые прикрепятся к материалам при сохранении статьи. */
    val pendingScans: List<UploadFile> = emptyList(),
    /** Версия курса, в которую входит статья; null — статья навыка без версии. */
    val courseVersionId: Int? = null,
    /** Текст статьи в Markdown. */
    val body: String = "",
)

/** Распознавание скана статьи: снятые страницы, ход задачи ИИ и готовый текст. */
data class ArticleScanState(
    val pages: List<UploadFile> = emptyList(),
    val attachOriginals: Boolean = true,
    val running: Boolean = false,
    val progress: String? = null,
    val error: String? = null,
    val result: String? = null,
)

/** Версия курса для выбора: «Шаблон · vN». */
data class CourseVersionOption(val version: CourseVersionDto, val templateName: String) {
    val label: String get() = "$templateName · v${version.versionNumber}"
    val description: String get() = version.title + if (version.published) " · опубликована" else " · черновик"
}

/** Фильтр списка статей по версии курса. */
sealed interface VersionFilter {
    data object All : VersionFilter
    data object WithoutVersion : VersionFilter
    data class Version(val id: Int) : VersionFilter
}

data class ArticlesUiState(
    val loading: Boolean = false,
    val articles: List<ArticleDto> = emptyList(),
    val linkedAssessments: Map<Int, List<AssessmentDto>> = emptyMap(),
    val skillAssessments: List<AssessmentDto> = emptyList(),
    val error: String? = null,
    val form: ArticleForm? = null,
    val formError: String? = null,
    val saving: Boolean = false,
    val materials: List<ArticleMaterialDto> = emptyList(),
    val materialBusy: Set<Int> = emptySet(),
    val deletingMaterial: ArticleMaterialDto? = null,
    val deletingArticle: ArticleDto? = null,
    val deleteBusy: Boolean = false,
    val versions: List<CourseVersionOption> = emptyList(),
    val versionFilter: VersionFilter = VersionFilter.All,
    val scan: ArticleScanState? = null,
    val bodyPreview: Boolean = false,
)

enum class PublishFilter(val label: String) { ALL("Все"), PUBLISHED("Опубликованные"), HIDDEN("Скрытые") }

class ArticleManagementViewModel(
    private val route: MentorArticlesRoute,
    val skills: MentorSkillsHolder,
    private val articlesApi: ArticlesApi,
    private val assessmentsApi: AssessmentsApi,
    private val coursesApi: CoursesApi,
    private val cache: ContextCache,
    private val aiApi: AiApi,
    val ai: AiFeatures,
) : BaseViewModel() {
    private val _state = MutableStateFlow(
        ArticlesUiState(versionFilter = route.courseVersionId?.let { VersionFilter.Version(it) } ?: VersionFilter.All),
    )
    val state = _state.asStateFlow()

    init {
        ai.ensureLoaded()
        launchSafe {
            skills.load(preferredSkillId = route.skillId)
            load()
        }
    }

    fun selectMembership(id: Int?) {
        skills.select(id)
        _state.update { it.copy(versionFilter = VersionFilter.All) }
        launchSafe { load() }
    }

    fun selectVersionFilter(filter: VersionFilter) = _state.update { it.copy(versionFilter = filter) }

    fun versionOption(id: Int?): CourseVersionOption? = _state.value.versions.firstOrNull { it.version.id == id }

    fun refresh() = launchSafe { load() }

    /** Связь восстановилась: догружаем то, что не загрузилось, и обновляем списки. */
    fun reloadAfterReconnect() = launchSafe {
        if (skills.needsLoad) skills.load(preferredSkillId = route.skillId)
        load()
    }

    private suspend fun load() = coroutineScope {
        val picker = skills.state.value
        val membershipId = picker.selectedMembershipId
        if (membershipId == null) {
            _state.update { it.copy(articles = emptyList(), linkedAssessments = emptyMap()) }
            return@coroutineScope
        }
        _state.update { it.copy(loading = true, error = null) }
        try {
            val articles = articlesApi.getAll(skillMembershipId = membershipId).sortedWith(compareBy({ it.ordinal }, { it.id }))
            val linked = articles.map { l -> async { l.id to runCatching { articlesApi.getAssessments(l.id) }.getOrDefault(emptyList()) } }
                .awaitAll().toMap()
            val assessments = runCatching { assessmentsApi.getAll(skillId = picker.selectedSkillId) }.getOrDefault(emptyList())
            val versions = runCatching { loadVersions(picker.selectedSkillId) }.getOrDefault(emptyList())
            _state.update {
                it.copy(loading = false, articles = articles, linkedAssessments = linked, skillAssessments = assessments, versions = versions)
            }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.userMessage()) }
        }
    }

    /** Версии всех шаблонов курса навыка (наставнику сервер отдаёт только его шаблоны). */
    private suspend fun loadVersions(skillId: Int?): List<CourseVersionOption> = coroutineScope {
        if (skillId == null) return@coroutineScope emptyList()
        coursesApi.getTemplates(skillId).map { template ->
            async { coursesApi.getVersions(template.id).map { CourseVersionOption(it, template.name) } }
        }.awaitAll().flatten().sortedWith(compareBy({ it.templateName.lowercase() }, { -it.version.versionNumber }))
    }

    /** Новая статья создаётся в версии, выбранной в фильтре. */
    fun openCreate() = _state.update {
        val version = (it.versionFilter as? VersionFilter.Version)?.id
        it.copy(form = ArticleForm(courseVersionId = version), formError = null, materials = emptyList())
    }

    fun openEdit(article: ArticleDto) {
        val assessmentIds = _state.value.linkedAssessments[article.id].orEmpty().map { it.id }.toSet()
        _state.update {
            it.copy(
                form = ArticleForm(
                    article.id, article.title, article.description.orEmpty(), article.publicVisible, assessmentIds,
                    courseVersionId = article.courseVersionId,
                    body = article.body.orEmpty(),
                ),
                formError = null,
                materials = emptyList(),
                scan = null,
                bodyPreview = false,
            )
        }
        loadMaterials(article.id)
    }

    private fun loadMaterials(articleId: Int) = launchSafe {
        val materials = articlesApi.getMaterials(articleId)
        _state.update { if (it.form?.id == articleId) it.copy(materials = materials) else it }
    }

    fun updateForm(transform: (ArticleForm) -> ArticleForm) = _state.update { s -> s.copy(form = s.form?.let(transform)) }

    fun closeForm() = _state.update { it.copy(form = null, formError = null, scan = null, bodyPreview = false) }

    fun toggleBodyPreview() = _state.update { it.copy(bodyPreview = !it.bodyPreview) }

    // region скан статьи

    fun toggleScan() = _state.update { it.copy(scan = if (it.scan == null) ArticleScanState() else null) }

    private fun updateScan(transform: (ArticleScanState) -> ArticleScanState) =
        _state.update { s -> s.copy(scan = s.scan?.let(transform)) }

    fun addScanPages(pages: List<UploadFile>) {
        if (pages.isNotEmpty()) updateScan { it.copy(pages = it.pages + pages, error = null, result = null) }
    }

    fun addScanFiles(files: List<PlatformFile>?) {
        if (files.isNullOrEmpty()) return
        launchSafe(onError = { e -> updateScan { it.copy(error = e.userMessage("Не удалось прочитать файл")) } }) {
            addScanPages(files.map { it.toUploadFile() })
        }
    }

    fun removeScanPage(index: Int) = updateScan { it.copy(pages = it.pages.filterIndexed { i, _ -> i != index }) }

    fun setAttachOriginals(value: Boolean) = updateScan { it.copy(attachOriginals = value) }

    fun scanError(message: String) = updateScan { it.copy(error = message) }

    fun startScan() {
        val scan = _state.value.scan ?: return
        if (scan.pages.isEmpty() || scan.running) return
        val articleId = _state.value.form?.id
        updateScan { it.copy(running = true, progress = "Загружаю страницы…", error = null, result = null) }
        launchSafe(onError = { e ->
            updateScan { it.copy(running = false, progress = null, error = e.userMessage("Не удалось распознать скан")) }
        }) {
            // Сканы прикрепляются при сохранении статьи (см. insertScanResult), а не при распознавании.
            val started = aiApi.scanArticle(scan.pages, articleId, false)
            val done = ai.awaitJob(started) { progress -> updateScan { it.copy(progress = progress ?: "Распознаю…") } }
            if (done.status == "done") {
                val markdown = done.result?.get("markdown")?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                updateScan { it.copy(running = false, progress = null, result = markdown) }
            } else {
                updateScan { it.copy(running = false, progress = null, error = done.error ?: "Скан не распознан") }
            }
        }
    }

    /** Вставляет распознанный текст в текст статьи: заменяет или дописывает в конец. */
    fun insertScanResult(append: Boolean) {
        val scan = _state.value.scan ?: return
        val recognized = scan.result ?: return
        updateForm { form ->
            val current = form.body.trim()
            form.copy(
                body = if (append && current.isNotEmpty()) "$current\n\n$recognized" else recognized,
                pendingScans = if (scan.attachOriginals) form.pendingScans + scan.pages else form.pendingScans,
            )
        }
        _state.update { it.copy(scan = null) }
    }

    // endregion

    fun addFiles(files: List<PlatformFile>?) {
        if (files.isNullOrEmpty()) return
        updateForm { it.copy(pendingFiles = (it.pendingFiles + files).distinctBy { f -> f.name }) }
    }

    private fun slug(value: String): String =
        value.trim().lowercase().replace(Regex("[^a-zа-яё0-9]+"), "-").trim('-').take(80).ifBlank { "article" }

    fun save() {
        val form = _state.value.form ?: return
        if (form.title.isBlank()) {
            _state.update { it.copy(formError = "Введите название статьи.") }
            return
        }
        _state.update { it.copy(saving = true, formError = null) }
        launchSafe(onError = { e -> _state.update { it.copy(saving = false, formError = e.userMessage("Не удалось сохранить статью")) } }) {
            val membership = skills.ensureSelectedActive()
            val existing = _state.value.articles.firstOrNull { it.id == form.id }
            val ordinal = existing?.ordinal ?: ((_state.value.articles.maxOfOrNull { it.ordinal } ?: 0) + 1)
            val request = ArticleRequest(
                skillId = membership.skillId,
                skillMembershipId = membership.membershipId,
                courseVersionId = form.courseVersionId,
                ordinal = ordinal,
                title = form.title.trim(),
                description = form.description.trim().ifBlank { null },
                contentFolderKey = existing?.contentFolderKey ?: "article-${form.id ?: nowKey()}-${slug(form.title)}",
                linkedAssessmentId = null,
                publicVisible = form.publicVisible,
                // Пустая строка удаляет текст статьи.
                body = form.body,
            )
            val article = if (form.id == null) articlesApi.create(request) else articlesApi.update(form.id, request)
            // Статья сохранена: дальше — связи с ассессментами и файлы (частичный успех показываем отдельно).
            _state.update { it.copy(form = it.form?.copy(id = article.id)) }
            articlesApi.setAssessments(article.id, form.assessmentIds.toList())
            if (form.pendingFiles.isNotEmpty() || form.pendingScans.isNotEmpty()) {
                val uploads = form.pendingFiles.map { it.toUploadFile() } + form.pendingScans
                articlesApi.uploadMaterials(article.id, uploads)
            }
            cache.invalidate()
            _state.update { it.copy(saving = false, form = null) }
            toast(if (form.id == null) "Статья создана" else "Статья сохранена")
            load()
        }
    }

    private fun nowKey(): Long = org.santayn.skillcheck.mobile.core.util.nowInstant().toEpochMilliseconds()

    fun downloadMaterial(material: ArticleMaterialDto) {
        val articleId = _state.value.form?.id ?: return
        _state.update { it.copy(materialBusy = it.materialBusy + material.id) }
        launchSafe(onError = { e ->
            _state.update { it.copy(materialBusy = it.materialBusy - material.id) }
            toast(e.userMessage("Не удалось скачать файл"))
        }) {
            val file = articlesApi.downloadMaterial(articleId, material.id, material.fileName).saveToCache()
            _state.update { it.copy(materialBusy = it.materialBusy - material.id) }
            runCatching { openWithDefaultApp(file) }.onFailure { toast("Нет приложения для открытия файла") }
        }
    }

    fun askDeleteMaterial(material: ArticleMaterialDto?) = _state.update { it.copy(deletingMaterial = material) }

    fun confirmDeleteMaterial() {
        val articleId = _state.value.form?.id ?: return
        val material = _state.value.deletingMaterial ?: return
        _state.update { it.copy(deleteBusy = true) }
        launchSafe(onError = { e ->
            _state.update { it.copy(deleteBusy = false, deletingMaterial = null) }
            toast(e.userMessage("Не удалось удалить файл"))
        }) {
            articlesApi.removeMaterial(articleId, material.id)
            _state.update { s -> s.copy(deleteBusy = false, deletingMaterial = null, materials = s.materials.filter { it.id != material.id }) }
            toast("Файл удалён")
        }
    }

    fun askDeleteArticle(article: ArticleDto?) = _state.update { it.copy(deletingArticle = article) }

    fun confirmDeleteArticle() {
        val article = _state.value.deletingArticle ?: return
        _state.update { it.copy(deleteBusy = true) }
        launchSafe(onError = { e ->
            _state.update { it.copy(deleteBusy = false, deletingArticle = null) }
            toast(e.userMessage("Не удалось удалить статью"))
        }) {
            articlesApi.remove(article.id)
            cache.invalidate()
            _state.update { it.copy(deleteBusy = false, deletingArticle = null) }
            toast("Статья удалена")
            load()
        }
    }
}

@Composable
fun ArticleManagementScreen(route: MentorArticlesRoute, role: WorkspaceRole, navigator: AppNavigator) {
    val vm = koinViewModel<ArticleManagementViewModel>(key = "articles-mgmt-${route.skillId}-${route.courseVersionId}") {
        parametersOf(route, role)
    }
    ReloadOnReconnect { vm.reloadAfterReconnect() }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    val picker by vm.skills.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var publish by rememberSaveable { mutableStateOf(PublishFilter.ALL) }
    var withAssessmentsOnly by rememberSaveable { mutableStateOf(false) }

    val filterVersion = (state.versionFilter as? VersionFilter.Version)?.let { vm.versionOption(it.id) }
    AppScreen(
        title = "Статьи",
        onBack = navigator::back,
        floatingActionButton = {
            if (picker.selected != null) {
                AppFab("Статья", onClick = vm::openCreate, accessibilityLabel = "Новая статья")
            }
        },
    ) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item { MentorSkillSelector(picker, vm::selectMembership, vm.skills.isAdmin) }
            if (picker.selected != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchField(query, { query = it }, placeholder = "Поиск статьи")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PublishFilter.entries.forEach { f -> AppFilterChip(publish == f, { publish = f }, f.label) }
                            AppFilterChip(withAssessmentsOnly, { withAssessmentsOnly = !withAssessmentsOnly }, "С ассессментами")
                        }
                        if (state.versions.isNotEmpty()) {
                            SelectField<VersionFilter>(
                                label = "Версия курса",
                                options = listOf(
                                    SelectOption<VersionFilter>(VersionFilter.All, "Все статьи навыка"),
                                    SelectOption<VersionFilter>(VersionFilter.WithoutVersion, "Без версии курса"),
                                ) + state.versions.map {
                                    SelectOption<VersionFilter>(VersionFilter.Version(it.version.id), it.label, it.description)
                                },
                                selected = state.versionFilter,
                                onSelect = { it?.let(vm::selectVersionFilter) },
                            )
                        }
                    }
                }
                if (filterVersion != null) {
                    item {
                        Banner(
                            "Сотрудники увидят эти статьи, когда администратор выдаст версию «${filterVersion.label}» команде " +
                                "в «Нагрузке наставников». Команда с выданной версией видит только статьи версии " +
                                "(если ей не назначены отдельные статьи).",
                            Tone.INFO,
                        )
                    }
                }
            }
            when {
                state.loading -> item { LoadingState() }
                state.error != null -> item { Banner(state.error!!, Tone.DANGER) }
                picker.selected != null && state.articles.isEmpty() -> item {
                    EmptyState("Статей пока нет", message = "Создайте первую статью навыка.", icon = Icons.Default.LibraryBooks)
                }
            }
            val filtered = state.articles.filter { l ->
                (query.isBlank() || l.title.contains(query.trim(), true) || l.description?.contains(query.trim(), true) == true) &&
                    when (publish) {
                        PublishFilter.ALL -> true
                        PublishFilter.PUBLISHED -> l.publicVisible
                        PublishFilter.HIDDEN -> !l.publicVisible
                    } &&
                    (!withAssessmentsOnly || state.linkedAssessments[l.id].orEmpty().isNotEmpty()) &&
                    when (val v = state.versionFilter) {
                        VersionFilter.All -> true
                        VersionFilter.WithoutVersion -> l.courseVersionId == null
                        is VersionFilter.Version -> l.courseVersionId == v.id
                    }
            }
            if (!state.loading && state.error == null && state.articles.isNotEmpty() && filtered.isEmpty()) {
                item {
                    if (filterVersion != null) {
                        EmptyState("В версии пока нет статей", message = "Создайте статью — она попадёт в эту версию курса.", icon = Icons.Default.LibraryBooks)
                    } else {
                        EmptyState("Ничего не найдено", message = "Измените поиск или фильтры.", icon = Icons.Default.LibraryBooks)
                    }
                }
            }
            items(filtered, key = { it.id }) { article ->
                val assessments = state.linkedAssessments[article.id].orEmpty()
                AppCard(onClick = { vm.openEdit(article) }) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusChip("№${article.ordinal}", Tone.PRIMARY)
                        StatusChip(if (article.publicVisible) "Опубликована" else "Скрыта", if (article.publicVisible) Tone.SUCCESS else Tone.WARNING)
                        StatusChip("Ассессментов: ${assessments.size}")
                        article.courseVersionId?.let { id ->
                            StatusChip(vm.versionOption(id)?.label ?: "Версия курса $id", Tone.INFO)
                        }
                    }
                    Text(article.title, style = MaterialTheme.typography.titleMedium)
                    article.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    if (assessments.isNotEmpty()) {
                        Text("Ассессменты: " + assessments.joinToString(", ") { it.title }, style = MaterialTheme.typography.bodySmall)
                    }
                    Row {
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { vm.askDeleteArticle(article) }) { Icon(Icons.Default.Delete, "Удалить статью") }
                    }
                }
            }
        }
    }

    state.form?.let { form -> ArticleEditor(form, state, vm) }

    state.deletingArticle?.let { article ->
        ConfirmDialog(
            title = "Удалить статью?",
            message = "Статья «${article.title}» и её материалы будут удалены.",
            confirmText = "Удалить",
            destructive = true,
            busy = state.deleteBusy,
            onConfirm = vm::confirmDeleteArticle,
            onDismiss = { vm.askDeleteArticle(null) },
        )
    }
}

/** Текст статьи: Markdown, просмотр и распознавание скана (камера, сканер документов, файлы). */
@Composable
private fun ArticleBodySection(form: ArticleForm, state: ArticlesUiState, vm: ArticleManagementViewModel) {
    val aiStatus by vm.ai.status.collectAsState()
    SectionTitle("Текст статьи") {
        if (form.body.isNotBlank()) {
            TextButton(onClick = vm::toggleBodyPreview) { Text(if (state.bodyPreview) "Править" else "Просмотр") }
        }
    }
    if (aiStatus?.articleScan == true) {
        AppOutlinedButton(
            if (state.scan == null) "Распознать скан" else "Скрыть распознавание",
            onClick = vm::toggleScan,
            icon = Icons.Default.DocumentScanner,
        )
    }
    state.scan?.let { scan -> ArticleScanPanel(scan, form, vm) }
    if (state.bodyPreview && form.body.isNotBlank()) {
        AppCard { MarkdownView(form.body) }
    } else {
        FormField(
            form.body, { v -> vm.updateForm { it.copy(body = v) } }, "Markdown",
            singleLine = false, minLines = 6,
            supportingText = "## Заголовок, - пункт, **жирный**, таблицы через |",
        )
    }
}

@Composable
private fun ArticleScanPanel(scan: ArticleScanState, form: ArticleForm, vm: ArticleManagementViewModel) {
    val scanner = rememberDocumentScanner(onResult = vm::addScanPages, onError = vm::scanError)
    val camera = rememberCameraPickerLauncher { file -> if (file != null) vm.addScanFiles(listOf(file)) }
    val files = rememberFilePickerLauncher(
        type = FileKitType.File(listOf("jpg", "jpeg", "png", "pdf")),
        mode = FileKitMode.Multiple(),
    ) { picked -> vm.addScanFiles(picked) }
    AppCard {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (scanner != null) {
                AppOutlinedButton("Сканировать", onClick = scanner, enabled = !scan.running, icon = Icons.Default.DocumentScanner)
            }
            AppOutlinedButton("Камера", onClick = { camera.launch() }, enabled = !scan.running, icon = Icons.Default.PhotoCamera)
            AppOutlinedButton("Файлы", onClick = { files.launch() }, enabled = !scan.running, icon = Icons.Default.AttachFile)
        }
        scan.pages.forEachIndexed { index, page ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text("Страница ${index + 1} · ${page.name}", Modifier.weight(1f))
                IconButton(onClick = { vm.removeScanPage(index) }, enabled = !scan.running) {
                    Icon(Icons.Default.Close, "Убрать страницу ${index + 1}")
                }
            }
        }
        CheckRow("Прикрепить сканы к материалам статьи", scan.attachOriginals, vm::setAttachOriginals, enabled = !scan.running)
        AppButton(
            scan.progress ?: "Распознать",
            onClick = vm::startScan,
            enabled = scan.pages.isNotEmpty() && !scan.running,
            icon = Icons.Default.AutoAwesome,
        )
        scan.error?.let { Banner(it, Tone.DANGER) }
        scan.result?.let { recognized ->
            AppCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) { MarkdownView(recognized) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    if (form.body.isBlank()) "Вставить в текст статьи" else "Заменить текст",
                    onClick = { vm.insertScanResult(append = false) },
                )
                if (form.body.isNotBlank()) {
                    AppOutlinedButton("Добавить в конец", onClick = { vm.insertScanResult(append = true) })
                }
            }
        }
    }
}

@Composable
private fun ArticleEditor(form: ArticleForm, state: ArticlesUiState, vm: ArticleManagementViewModel) {
    val picker = rememberFilePickerLauncher(type = FileKitType.File(), mode = FileKitMode.Multiple()) { files -> vm.addFiles(files) }
    EditorDialog(
        title = if (form.id == null) "Новая статья" else "Редактирование статьи",
        onDismiss = vm::closeForm,
        onSave = vm::save,
        busy = state.saving,
        error = state.formError,
        snapshot = form,
    ) {
        FormField(form.title, { v -> vm.updateForm { it.copy(title = v) } }, "Название", required = true, maxLength = 200)
        FormField(form.description, { v -> vm.updateForm { it.copy(description = v) } }, "Описание",
            singleLine = false, minLines = 4, maxLength = 2000)
        SwitchRow("Опубликовать для сотрудников", form.publicVisible, { v -> vm.updateForm { it.copy(publicVisible = v) } })
        if (state.versions.isNotEmpty() || form.courseVersionId != null) {
            SelectField(
                label = "Версия курса",
                options = state.versions.map { SelectOption(it.version.id, it.label, it.description) },
                selected = form.courseVersionId,
                onSelect = { id -> vm.updateForm { it.copy(courseVersionId = id) } },
                allowClear = true,
                placeholder = "Без версии (статья навыка)",
            )
        }
        MultiSelectField(
            label = "Ассессменты статьи",
            options = state.skillAssessments.map { SelectOption(it.id, it.title, "Вопросов: ${it.questionCount}") },
            selected = form.assessmentIds,
            onChange = { ids -> vm.updateForm { it.copy(assessmentIds = ids) } },
            placeholder = if (state.skillAssessments.isEmpty()) "У навыка нет ассессментов" else "Не выбраны",
        )

        ArticleBodySection(form, state, vm)

        SectionTitle("Материалы")
        if (form.id != null && state.materials.isEmpty()) {
            Text("Материалы не загружены.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.materials.forEach { material ->
            MaterialRow(
                name = material.fileName,
                size = material.sizeBytes,
                busy = material.id in state.materialBusy,
                onClick = { vm.downloadMaterial(material) },
                trailing = {
                    IconButton(onClick = { vm.askDeleteMaterial(material) }) { Icon(Icons.Default.Delete, "Удалить файл") }
                },
            )
        }
        form.pendingScans.forEachIndexed { index, page ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(page.name)
                        Text("Будет загружен при сохранении", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.updateForm { it.copy(pendingScans = it.pendingScans.filterIndexed { i, _ -> i != index }) } }) {
                        Icon(Icons.Default.Close, "Убрать")
                    }
                }
            }
        }
        form.pendingFiles.forEach { file ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(file.name)
                        Text("Будет загружен при сохранении", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.updateForm { it.copy(pendingFiles = it.pendingFiles - file) } }) {
                        Icon(Icons.Default.Close, "Убрать")
                    }
                }
            }
        }
        AppOutlinedButton("Добавить файлы", onClick = { picker.launch() }, icon = Icons.Default.AttachFile)
        Text("Максимальный размер файла — 50 МБ.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    state.deletingMaterial?.let { material ->
        ConfirmDialog(
            title = "Удалить файл?",
            message = "Файл «${material.fileName}» будет удалён из статьи.",
            confirmText = "Удалить",
            destructive = true,
            busy = state.deleteBusy,
            onConfirm = vm::confirmDeleteMaterial,
            onDismiss = { vm.askDeleteMaterial(null) },
        )
    }
}
