package org.santayn.skillcheck.mobile.feature.learning

import androidx.compose.foundation.layout.Box
import org.santayn.skillcheck.mobile.domain.markdownPlainText
import org.santayn.skillcheck.mobile.core.ui.MarkdownView
import org.santayn.skillcheck.mobile.core.ui.AppTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import org.santayn.skillcheck.mobile.core.ui.design.Design
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Topic
import androidx.compose.material3.CircularProgressIndicator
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.core.files.formatFileSize
import org.santayn.skillcheck.mobile.core.files.openWithDefaultApp
import org.santayn.skillcheck.mobile.core.files.saveToCache
import org.santayn.skillcheck.mobile.core.files.OfflineFiles
import org.santayn.skillcheck.mobile.core.network.ApiException
import org.santayn.skillcheck.mobile.core.ui.SpeakButton
import org.santayn.skillcheck.mobile.core.network.userMessage
import org.santayn.skillcheck.mobile.core.session.SessionManager
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.Banner
import org.santayn.skillcheck.mobile.core.ui.BaseViewModel
import org.santayn.skillcheck.mobile.core.ui.BusyButton
import org.santayn.skillcheck.mobile.core.ui.CollectMessages
import org.santayn.skillcheck.mobile.core.ui.EmptyState
import org.santayn.skillcheck.mobile.core.ui.LoadState
import org.santayn.skillcheck.mobile.core.ui.LoadStateContent
import org.santayn.skillcheck.mobile.core.ui.NavCard
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.SearchField
import org.santayn.skillcheck.mobile.core.ui.SectionTitle
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.core.util.formatDuration
import org.santayn.skillcheck.mobile.data.api.LearningApi
import org.santayn.skillcheck.mobile.data.api.SkillsApi
import org.santayn.skillcheck.mobile.data.model.PublicArticleDto
import org.santayn.skillcheck.mobile.data.model.PublicMaterialDto
import org.santayn.skillcheck.mobile.data.model.PublicSkillDto
import org.santayn.skillcheck.mobile.data.model.PublicAssessmentDto
import org.santayn.skillcheck.mobile.domain.ContextCache
import org.santayn.skillcheck.mobile.domain.EmployeeContextLoader
import org.santayn.skillcheck.mobile.domain.MentorContextLoader
import org.santayn.skillcheck.mobile.domain.sortedByName
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import org.santayn.skillcheck.mobile.navigation.ArticleRoute
import org.santayn.skillcheck.mobile.navigation.SkillDetailsRoute
import org.santayn.skillcheck.mobile.navigation.SkillArticlesRoute
import org.santayn.skillcheck.mobile.navigation.MentorTopicsRoute
import org.santayn.skillcheck.mobile.navigation.AssessmentRoute

// region Skills list (views/skills/SkillsView.vue)

data class SkillItem(val id: Int, val name: String, val description: String?, val departmentId: Int?)

data class SkillsData(val items: List<SkillItem>, val emptyReason: String?)

class SkillsViewModel(
    private val role: WorkspaceRole,
    private val session: SessionManager,
    private val skills: SkillsApi,
    private val employeeLoader: EmployeeContextLoader,
    private val mentorLoader: MentorContextLoader,
    private val cache: ContextCache,
) : BaseViewModel() {
    private val _state = MutableStateFlow<LoadState<SkillsData>>(LoadState.Loading)
    val state = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    init {
        load()
    }

    fun load(force: Boolean = false) {
        if (_state.value !is LoadState.Ready) _state.value = LoadState.Loading else _refreshing.value = true
        launchSafe(onError = {
            _refreshing.value = false
            if (_state.value is LoadState.Ready) toast(it.userMessage()) else _state.value = LoadState.Error(it.userMessage())
        }) {
            if (force) cache.invalidate()
            val user = session.currentUser
            val data = when (role) {
                WorkspaceRole.ADMIN -> SkillsData(
                    skills.getAll().sortedByName { it.name }.map { SkillItem(it.id, it.name, it.description, null) },
                    "В каталоге пока нет навыков.",
                )
                WorkspaceRole.MENTOR -> {
                    val ctx = mentorLoader.load(user?.personId, isAdmin = false)
                    SkillsData(
                        ctx.skills.map { SkillItem(it.id, it.name, it.description, null) },
                        "Вы пока не закреплены ни за одним навыком. Обратитесь к администратору.",
                    )
                }
                WorkspaceRole.EMPLOYEE -> {
                    val ctx = employeeLoader.load(user?.personId)
                    SkillsData(
                        ctx.skills.map { SkillItem(it.id, it.name, it.description, ctx.departmentIdForSkill(it.id)) },
                        if (!ctx.hasActiveTeam) {
                            "Вы пока не состоите в активной учебной команде. Обратитесь к администратору."
                        } else {
                            "Для вашей команды пока не назначены навыки."
                        },
                    )
                }
            }
            _state.value = LoadState.Ready(data)
            _refreshing.value = false
        }
    }
}

@Composable
fun SkillsScreen(role: WorkspaceRole, navigator: AppNavigator) {
    val vm = koinViewModel<SkillsViewModel> { parametersOf(role) }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val title = when (role) {
        WorkspaceRole.MENTOR -> "Мои навыки"
        WorkspaceRole.ADMIN -> "Доступные навыки"
        WorkspaceRole.EMPLOYEE -> "Навыки"
    }
    AppScreen(
        title = title,
        actions = { IconButton(onClick = { vm.load(force = true) }) { Icon(Icons.Default.Refresh, "Обновить") } },
    ) { padding ->
        LoadStateContent(state, onRetry = { vm.load() }, refreshing = refreshing, onRefresh = { vm.load(true) }) { data ->
            val filtered = data.items.filter {
                query.isBlank() || it.name.contains(query.trim(), true) || it.description?.contains(query.trim(), true) == true
            }
            ScreenList(contentPadding = screenPadding(padding)) {
                if (data.items.size > 4) item { SearchField(query, { query = it }, placeholder = "Поиск навыка") }
                if (data.items.isEmpty()) {
                    item { EmptyState("Навыков нет", message = data.emptyReason, icon = Icons.AutoMirrored.Filled.MenuBook) }
                } else if (filtered.isEmpty()) {
                    item { EmptyState("Ничего не найдено", message = "Измените поисковый запрос") }
                }
                items(filtered, key = { it.id }) { skill ->
                    NavCard(
                        title = skill.name,
                        description = skill.description,
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        onClick = { navigator.open(SkillDetailsRoute(skill.id, skill.departmentId)) },
                    )
                }
            }
        }
    }
}

// endregion

// region Skill details (views/skills/SkillDetailsView.vue)

class SkillDetailsViewModel(
    private val skillId: Int,
    private val role: WorkspaceRole,
    private val learning: LearningApi,
    private val skills: SkillsApi,
) : BaseViewModel() {
    private val _state = MutableStateFlow<LoadState<PublicSkillDto>>(LoadState.Loading)
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = LoadState.Loading
        launchSafe(onError = { _state.value = LoadState.Error(it.userMessage()) }) {
            _state.value = LoadState.Ready(
                if (role == WorkspaceRole.EMPLOYEE) {
                    learning.getSkill(skillId)
                } else {
                    skills.getById(skillId).let { PublicSkillDto(it.id, it.name, it.description) }
                }
            )
        }
    }
}

@Composable
fun SkillDetailsScreen(route: SkillDetailsRoute, role: WorkspaceRole, navigator: AppNavigator) {
    val vm = koinViewModel<SkillDetailsViewModel>(key = "skill-${route.skillId}") {
        parametersOf(route.skillId, role)
    }
    val state by vm.state.collectAsState()
    val title = (state as? LoadState.Ready)?.data?.name ?: "Навык"
    AppScreen(title = title, onBack = navigator::back) { padding ->
        LoadStateContent(state, onRetry = vm::load) { skill ->
            ScreenList(contentPadding = screenPadding(padding)) {
                item {
                    AppCard {
                        Text(skill.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            skill.description?.takeIf { it.isNotBlank() } ?: "Описание не указано.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item { SectionTitle("Разделы") }
                if (role == WorkspaceRole.EMPLOYEE) {
                    item {
                        NavCard(
                            "Статьи",
                            description = "Материалы статей и ассессменты",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                        ) { navigator.open(SkillArticlesRoute(route.skillId, route.departmentId)) }
                    }
                } else {
                    item {
                        NavCard(
                            "Темы навыка",
                            description = "Темы, вопросы и ассессменты по навыку",
                            icon = Icons.Default.Topic,
                        ) { navigator.open(MentorTopicsRoute(route.skillId)) }
                    }
                }
            }
        }
    }
}

// endregion

// region Skill articles (views/articles/SkillArticlesView.vue)

data class SkillArticlesData(val skill: PublicSkillDto, val articles: List<PublicArticleDto>)

class SkillArticlesViewModel(
    private val skillId: Int,
    private val learning: LearningApi,
) : BaseViewModel() {
    private val _state = MutableStateFlow<LoadState<SkillArticlesData>>(LoadState.Loading)
    val state = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    init {
        load()
    }

    fun load(refresh: Boolean = false) {
        if (refresh) _refreshing.value = true else _state.value = LoadState.Loading
        launchSafe(onError = {
            _refreshing.value = false
            _state.value = LoadState.Error(it.userMessage())
        }) {
            val skill = learning.getSkill(skillId)
            val articles = learning.getSkillArticles(skillId).sortedWith(compareBy({ it.ordinal }, { it.id }))
            _state.value = LoadState.Ready(SkillArticlesData(skill, articles))
            _refreshing.value = false
        }
    }
}

@Composable
fun SkillArticlesScreen(route: SkillArticlesRoute, navigator: AppNavigator) {
    val vm = koinViewModel<SkillArticlesViewModel>(key = "articles-${route.skillId}") { parametersOf(route.skillId) }
    val state by vm.state.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    AppScreen(
        title = "Статьи",
        subtitle = (state as? LoadState.Ready)?.data?.skill?.name,
        onBack = navigator::back,
    ) { padding ->
        LoadStateContent(state, onRetry = { vm.load() }, refreshing = refreshing, onRefresh = { vm.load(true) }) { data ->
            ScreenList(contentPadding = screenPadding(padding)) {
                if (data.articles.isEmpty()) {
                    item { EmptyState("Статей пока нет", message = "Наставник ещё не опубликовал статьи по навыку.") }
                }
                items(data.articles, key = { it.id }) { article ->
                    NavCard(
                        title = "${article.ordinal}. ${article.title}",
                        description = article.description,
                        icon = Icons.Default.Description,
                        onClick = { navigator.open(ArticleRoute(article.id, route.skillId)) },
                    )
                }
            }
        }
    }
}

// endregion

// region Article details (views/articles/ArticleDetailsView.vue)

data class ArticleData(
    val article: PublicArticleDto,
    val materials: List<PublicMaterialDto>,
    val assessments: List<PublicAssessmentDto>,
    val materialsError: String? = null,
    val assessmentsError: String? = null,
    /** Материалы, сохранённые на устройстве (открываются без сети). */
    val savedMaterialIds: Set<Int> = emptySet(),
)

class ArticleViewModel(
    private val articleId: Int,
    private val learning: LearningApi,
    private val offlineFiles: OfflineFiles,
) : BaseViewModel() {
    private val _state = MutableStateFlow<LoadState<ArticleData>>(LoadState.Loading)
    val state = _state.asStateFlow()
    /** Скачиваемые материалы: id → доля 0..1 (null — размер неизвестен). */
    private val _downloading = MutableStateFlow<Map<Int, Float?>>(emptyMap())
    val downloading = _downloading.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    init {
        load()
    }

    fun load(refresh: Boolean = false) {
        if (refresh) _refreshing.value = true else _state.value = LoadState.Loading
        launchSafe(onError = {
            _refreshing.value = false
            _state.value = LoadState.Error(it.userMessage())
        }) {
            val article = learning.getArticle(articleId)
            val materials = runCatching { learning.getArticleMaterials(articleId) }
            val assessments = runCatching { learning.getArticleAssessments(articleId) }
            _state.value = LoadState.Ready(
                ArticleData(
                    article = article,
                    materials = materials.getOrDefault(emptyList()),
                    assessments = assessments.getOrDefault(emptyList()),
                    materialsError = materials.exceptionOrNull()?.userMessage(),
                    assessmentsError = assessments.exceptionOrNull()?.userMessage(),
                    savedMaterialIds = offlineFiles.savedMaterialIds(articleId),
                )
            )
            _refreshing.value = false
        }
    }

    /**
     * Скачивает материал и сохраняет его для просмотра без сети.
     * Если связи нет, открывает ранее сохранённую копию.
     */
    fun download(material: PublicMaterialDto) {
        if (material.id in _downloading.value) return
        _downloading.update { it + (material.id to null) }
        launchSafe(onError = { error ->
            _downloading.update { map -> map - material.id }
            toast("Не удалось скачать файл: ${error.userMessage()}")
        }) {
            val file = try {
                offlineFiles.save(articleId, material.id) { open ->
                    learning.downloadMaterialTo(articleId, material.id, material.fileName, open) { progress ->
                        _downloading.update { map -> if (material.id in map) map + (material.id to progress) else map }
                    }
                }.also { markSaved(material.id) }
            } catch (e: ApiException) {
                if (!e.isConnectivityProblem) throw e
                val saved = offlineFiles.find(articleId, material.id) ?: throw e
                toast("Нет связи — открыта сохранённая копия")
                saved
            }
            _downloading.update { it - material.id }
            runCatching { openWithDefaultApp(file) }
                .onFailure { toast("Файл сохранён, но нет приложения для его открытия") }
        }
    }

    /** Формат текста статьи, который сейчас скачивается (docx/pdf). */
    private val _exporting = MutableStateFlow<String?>(null)
    val exporting = _exporting.asStateFlow()

    fun exportText(format: String) {
        if (_exporting.value != null) return
        _exporting.value = format
        launchSafe(onError = { error ->
            _exporting.value = null
            toast("Не удалось скачать файл: ${error.userMessage()}")
        }) {
            val file = learning.exportArticleText(articleId, format).saveToCache()
            _exporting.value = null
            runCatching { openWithDefaultApp(file) }
                .onFailure { toast("Файл сохранён, но нет приложения для его открытия") }
        }
    }

    private fun markSaved(materialId: Int) {
        _state.update { current ->
            if (current is LoadState.Ready) {
                LoadState.Ready(current.data.copy(savedMaterialIds = current.data.savedMaterialIds + materialId))
            } else {
                current
            }
        }
    }
}

@Composable
fun ArticleScreen(route: ArticleRoute, navigator: AppNavigator) {
    val vm = koinViewModel<ArticleViewModel>(key = "article-${route.articleId}") { parametersOf(route.articleId) }
    CollectMessages(vm)
    val state by vm.state.collectAsState()
    val downloading by vm.downloading.collectAsState()
    val exporting by vm.exporting.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val article = (state as? LoadState.Ready)?.data?.article
    // Название статьи — в шапке экрана (ArticleHero), в верхней панели — курс.
    AppScreen(title = article?.courseName ?: "Статья", onBack = navigator::back) { padding ->
        LoadStateContent(state, onRetry = { vm.load() }, refreshing = refreshing, onRefresh = { vm.load(true) }) { data ->
            ScreenList(contentPadding = screenPadding(padding)) {
                item { ArticleHero(data.article) }

                val body = data.article.body?.takeIf { it.isNotBlank() }
                if (body != null) {
                    item {
                        SectionTitle("Текст статьи") {
                            SpeakButton(key = "article-body-${data.article.id}", text = { markdownPlainText(body) })
                        }
                    }
                    item { AppCard { MarkdownView(body) } }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("pdf", "docx").forEach { format ->
                                BusyButton(
                                    text = format.uppercase(),
                                    onClick = { vm.exportText(format) },
                                    modifier = Modifier.weight(1f),
                                    busy = exporting == format,
                                    enabled = exporting == null,
                                    outlined = true,
                                    icon = Icons.Default.Download,
                                )
                            }
                        }
                    }
                }

                item { SectionTitle("Материалы") }
                if (data.materialsError != null) item { Banner(data.materialsError, Tone.DANGER) }
                if (data.materials.isEmpty() && data.materialsError == null) {
                    item { Text("К статье не приложены материалы.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(data.materials, key = { "m${it.id}" }) { material ->
                    MaterialRow(
                        name = material.fileName,
                        size = material.sizeBytes,
                        busy = material.id in downloading,
                        progress = downloading[material.id],
                        savedOffline = material.id in data.savedMaterialIds,
                        onClick = { vm.download(material) },
                    )
                }

                item { SectionTitle("Ассессменты") }
                if (data.assessmentsError != null) item { Banner(data.assessmentsError, Tone.DANGER) }
                if (data.assessments.isEmpty() && data.assessmentsError == null) {
                    item { Text("К статье не привязаны ассессменты.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(data.assessments, key = { "t${it.id}-${it.assignmentId}" }) { assessment ->
                    AssessmentCard(assessment) {
                        val assignmentId = assessment.assignmentId ?: return@AssessmentCard
                        navigator.open(AssessmentRoute(assessment.id, assignmentId, route.articleId, route.skillId ?: data.article.skillId))
                    }
                }
            }
        }
    }
}

@Composable
fun MaterialRow(
    name: String,
    size: Long,
    busy: Boolean,
    onClick: () -> Unit,
    savedOffline: Boolean = false,
    /** Доля скачанного при [busy]; null — размер неизвестен. */
    progress: Float? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FileTypeTile(name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    formatFileSize(size) + when {
                        busy && progress != null -> " · скачивание ${(progress * 100).toInt()} %"
                        busy -> " · скачивание…"
                        savedOffline -> " · сохранён на устройстве"
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (busy) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    if (savedOffline) Icons.Default.DownloadDone else Icons.Default.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trailing?.invoke()
        }
    }
}

/** Плитка типа файла: видео — тёмная с «плей», документы — подпись расширения. */
@Composable
private fun FileTypeTile(name: String) {
    val ext = name.substringAfterLast('.', "").lowercase()
    val video = ext in setOf("mp4", "mov", "mkv", "webm", "avi")
    val image = ext in setOf("jpg", "jpeg", "png", "gif", "webp", "heic")
    Box(
        Modifier.size(width = 56.dp, height = 48.dp).clip(Design.tokens.tileShape)
            .background(if (video) MaterialTheme.colorScheme.inverseSurface else AppTheme.status.primarySoft),
        contentAlignment = Alignment.Center,
    ) {
        when {
            video -> Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.inverseOnSurface)
            image -> Icon(Icons.Default.Image, contentDescription = null, tint = AppTheme.status.primarySoftText)
            ext.isNotEmpty() && ext.length <= 4 -> Text(
                ext.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AppTheme.status.primarySoftText,
            )
            else -> Icon(Icons.Default.Description, contentDescription = null, tint = AppTheme.status.primarySoftText)
        }
    }
}

@Composable
private fun AssessmentCard(assessment: PublicAssessmentDto, onStart: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(assessment.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        if (!assessment.description.isNullOrBlank()) {
            Text(assessment.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusChip("Вопросов: ${assessment.questionCount}")
            formatDuration(assessment.duration)?.let { StatusChip(it) }
            if (assessment.attemptsAllowed > 0) {
                StatusChip(
                    "Попыток осталось: ${assessment.attemptsRemaining} из ${assessment.attemptsAllowed}",
                    if (assessment.attemptsRemaining > 0) Tone.INFO else Tone.WARNING,
                )
            }
            if (assessment.canResume) StatusChip("Есть незавершённая попытка", Tone.WARNING)
        }
        if (!assessment.available && !assessment.statusMessage.isNullOrBlank()) {
            Banner(assessment.statusMessage, Tone.WARNING)
        }
        val canStart = assessment.assignmentId != null && (assessment.canResume || assessment.available)
        if (canStart) {
            BusyButton(
                text = if (assessment.canResume) "Продолжить ассессмент" else "Пройти ассессмент",
                onClick = onStart,
                accent = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// endregion
