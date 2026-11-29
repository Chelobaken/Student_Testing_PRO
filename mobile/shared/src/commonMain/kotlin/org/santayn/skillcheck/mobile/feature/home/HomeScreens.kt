package org.santayn.skillcheck.mobile.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.core.ui.CollectMessages
import org.santayn.skillcheck.mobile.core.ui.ReloadOnReconnect
import org.santayn.skillcheck.mobile.core.ui.design.Design
import org.santayn.skillcheck.mobile.core.ui.design.DesignTheme
import org.santayn.skillcheck.mobile.core.platform.platformName
import org.santayn.skillcheck.mobile.core.session.SessionManager
import org.santayn.skillcheck.mobile.core.session.SessionState
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.core.storage.AppSettings
import org.santayn.skillcheck.mobile.core.ui.AppCard
import org.santayn.skillcheck.mobile.core.ui.AppScreen
import org.santayn.skillcheck.mobile.core.ui.InfoRow
import org.santayn.skillcheck.mobile.core.ui.NavCard
import org.santayn.skillcheck.mobile.core.ui.ScreenList
import org.santayn.skillcheck.mobile.core.ui.screenPadding
import org.santayn.skillcheck.mobile.core.ui.SectionTitle
import org.santayn.skillcheck.mobile.core.ui.StatusChip
import org.santayn.skillcheck.mobile.core.ui.Tone
import org.santayn.skillcheck.mobile.navigation.AboutRoute
import org.santayn.skillcheck.mobile.navigation.AppNavigator
import org.santayn.skillcheck.mobile.navigation.MenuEntry
import org.santayn.skillcheck.mobile.navigation.Menus

/**
 * Главная страница по рабочей роли (views/HomeView.vue).
 * Данные — [HomeViewModel] (общие для всех тем), компоновка — своя у каждой темы оформления.
 */
@Composable
fun HomeScreen(role: WorkspaceRole, navigator: AppNavigator) {
    val session = koinInject<SessionManager>()
    val state by session.state.collectAsState()
    val user = (state as? SessionState.LoggedIn)?.user
    val vm = koinViewModel<HomeViewModel>(key = "home-$role") { parametersOf(role) }
    CollectMessages(vm)
    val employee by vm.employee.collectAsState()
    ReloadOnReconnect { vm.load() }
    val name = greetingName(user?.person?.firstName, user?.displayName.orEmpty())

    when (Design.tokens.theme) {
        DesignTheme.BUSINESS -> BusinessHome(role, name, employee, onRetry = vm::load, navigator = navigator)
        DesignTheme.STUDIO -> StudioHome(role, name, employee, onRetry = vm::load, navigator = navigator)
        DesignTheme.SPRINT -> SprintHome(role, name, employee, onRetry = vm::load, navigator = navigator)
    }
}

/** Экран-хаб с пунктами меню (вкладки «Контент», «Структура», «Доступ»). */
@Composable
fun MenuHubScreen(title: String, entries: List<MenuEntry>, navigator: AppNavigator) {
    AppScreen(title = title) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            items(entries) { entry ->
                NavCard(entry.title, description = entry.description, icon = entry.icon) { navigator.open(entry.route) }
            }
        }
    }
}

/** О системе (views/AboutView.vue). */
@Composable
fun AboutScreen(navigator: AppNavigator) {
    AppScreen(title = "О системе", onBack = navigator::back) { padding ->
        ScreenList(contentPadding = screenPadding(padding)) {
            item {
                AppCard {
                    Text("Skill Check PRO", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Система обучения и тестирования сотрудников: навыки, статьи с материалами, " +
                            "ассессменты с разными типами вопросов и результаты.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { SectionTitle("Сотрудникам") }
            item {
                AppCard {
                    Text("Изучайте статьи и материалы своих навыков, проходите ассессменты и смотрите результаты. " +
                        "Черновик ответов сохраняется на устройстве — можно продолжить после перезапуска.")
                }
            }
            item { SectionTitle("Наставникам") }
            item {
                AppCard {
                    Text("Ведите темы и банк вопросов (в том числе импорт из Word), создавайте ассессменты и назначайте их командам, " +
                        "управляйте статьями, материалами и шаблонами курса, смотрите результаты сотрудников.")
                }
            }
            item { SectionTitle("Администраторам") }
            item {
                AppCard {
                    Text("Настраивайте департаменты, команды, навыки, нагрузку наставников, пользователей, роли и права, " +
                        "делайте резервные копии базы данных.")
                }
            }
            item { SectionTitle("Приложение") }
            item {
                AppCard {
                    InfoRow("Версия", "1.0")
                    InfoRow("Платформа", platformName)
                }
            }
        }
    }
}
