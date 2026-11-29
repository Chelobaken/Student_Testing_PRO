package org.santayn.skillcheck.mobile.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Topic
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole

/*
 * Маршруты приложения (frontend/src/router/routes).
 */

// Общие
@Serializable data object HomeRoute
@Serializable data object ProfileRoute
@Serializable data object AboutRoute
@Serializable data object ResultsRoute

// Навыки и обучение сотрудника
@Serializable data object SkillsRoute
@Serializable data class SkillDetailsRoute(val skillId: Int, val departmentId: Int? = null)
@Serializable data class SkillArticlesRoute(val skillId: Int, val departmentId: Int? = null)
@Serializable data class ArticleRoute(val articleId: Int, val skillId: Int? = null)
@Serializable data class AssessmentRoute(
    val assessmentId: Int,
    val assignmentId: Int,
    val articleId: Int? = null,
    val skillId: Int? = null,
)

// Наставник (и админ в режиме администратора)
@Serializable data object MentorContentRoute
@Serializable data class MentorTopicsRoute(val skillId: Int? = null)
@Serializable data class MentorQuestionsRoute(val skillId: Int? = null, val topicId: Int? = null)
@Serializable data class MentorAssessmentCreateRoute(val skillId: Int? = null, val topicId: Int? = null)
/** [courseVersionId] — открыть статьи этой версии курса (переход из «Шаблонов курса»). */
@Serializable data class MentorArticlesRoute(val skillId: Int? = null, val courseVersionId: Int? = null)
@Serializable data class MentorCoursesRoute(val skillId: Int? = null)
@Serializable data object MentorWorkloadRoute
@Serializable data object MentorReviewRoute

// Администратор
@Serializable data object AdminStructureRoute
@Serializable data object AdminAccessRoute
@Serializable data object AdminUsersRoute
@Serializable data object AdminRolesRoute
@Serializable data object AdminDepartmentsRoute
@Serializable data object AdminTeamsRoute
@Serializable data object AdminSkillsRoute
@Serializable data object AdminDepartmentSkillsRoute
@Serializable data object AdminMentorSkillsRoute
@Serializable data object AdminMentoringRoute
@Serializable data object AdminBackupsRoute

/** Вкладка нижней панели. */
data class BottomTab(val route: Any, val label: String, val icon: ImageVector)

/**
 * Нижняя панель по рабочей роли (адаптация WORKSPACE_NAVIGATION из navigation.config.js).
 */
fun bottomTabsFor(role: WorkspaceRole): List<BottomTab> = when (role) {
    WorkspaceRole.EMPLOYEE -> listOf(
        BottomTab(HomeRoute, "Главная", Icons.Default.Home),
        BottomTab(SkillsRoute, "Навыки", Icons.AutoMirrored.Filled.MenuBook),
        BottomTab(ResultsRoute, "Результаты", Icons.Default.Assessment),
        BottomTab(ProfileRoute, "Профиль", Icons.Default.Person),
    )
    WorkspaceRole.MENTOR -> listOf(
        BottomTab(HomeRoute, "Главная", Icons.Default.Home),
        BottomTab(SkillsRoute, "Навыки", Icons.AutoMirrored.Filled.MenuBook),
        BottomTab(MentorContentRoute, "Контент", Icons.Default.Widgets),
        BottomTab(ResultsRoute, "Результаты", Icons.Default.Assessment),
        BottomTab(ProfileRoute, "Профиль", Icons.Default.Person),
    )
    WorkspaceRole.ADMIN -> listOf(
        BottomTab(HomeRoute, "Главная", Icons.Default.Home),
        BottomTab(AdminStructureRoute, "Структура", Icons.Default.AccountTree),
        BottomTab(MentorContentRoute, "Контент", Icons.Default.Widgets),
        BottomTab(AdminAccessRoute, "Доступ", Icons.Default.Security),
        BottomTab(ProfileRoute, "Профиль", Icons.Default.Person),
    )
}

/** Пункт меню-хаба / главной страницы. */
data class MenuEntry(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val route: Any,
)

object Menus {
    val mentorContent = listOf(
        MenuEntry("Темы навыка", "Библиотека тем выбранного навыка", Icons.Default.Topic, MentorTopicsRoute()),
        MenuEntry("Вопросы", "Банк вопросов, импорт из Word", Icons.Default.Quiz, MentorQuestionsRoute()),
        MenuEntry("Создать ассессмент", "Мастер создания ассессмента и назначения командам", Icons.Default.PlaylistAddCheck, MentorAssessmentCreateRoute()),
        MenuEntry("Статьи", "Статьи, материалы и привязка ассессментов", Icons.Default.LibraryBooks, MentorArticlesRoute()),
        MenuEntry("Шаблоны курса", "Шаблоны и версии курса", Icons.Default.CollectionsBookmark, MentorCoursesRoute()),
        MenuEntry("Проверка ответов", "Свободные ответы, которые нужно посмотреть", Icons.Default.FactCheck, MentorReviewRoute),
    )

    val mentorWorkload = MenuEntry("Моя нагрузка", "Назначенная нагрузка наставников", Icons.Default.Work, MentorWorkloadRoute)

    val adminStructure = listOf(
        MenuEntry("Департаменты", "Справочник департаментов", Icons.Default.Domain, AdminDepartmentsRoute),
        MenuEntry("Команды", "Команды и их сотрудники", Icons.Default.Groups, AdminTeamsRoute),
        MenuEntry("Справочник навыков", "Каталог учебных навыков", Icons.AutoMirrored.Filled.MenuBook, AdminSkillsRoute),
        MenuEntry("Навыки департаментов", "Какие навыки читаются на департаменте", Icons.Default.Class, AdminDepartmentSkillsRoute),
        MenuEntry("Наставники и навыки", "Закрепление наставников за навыками", Icons.Default.SupervisorAccount, AdminMentorSkillsRoute),
        MenuEntry("Нагрузка наставников", "Назначения наставников командам", Icons.Default.Work, AdminMentoringRoute),
    )

    val adminAccess = listOf(
        MenuEntry("Пользователи", "Учётные записи, персоны и роли", Icons.Default.Badge, AdminUsersRoute),
        MenuEntry("Роли и права", "Роли и набор прав", Icons.Default.Security, AdminRolesRoute),
        MenuEntry("Резервные копии", "Выгрузка и восстановление базы данных", Icons.Default.Backup, AdminBackupsRoute),
    )

    val results = MenuEntry("Результаты", "Результаты прохождения ассессментов", Icons.Default.Assessment, ResultsRoute)
    val skills = MenuEntry("Навыки", "Учебные навыки", Icons.AutoMirrored.Filled.MenuBook, SkillsRoute)
    val profile = MenuEntry("Профиль", "Учётная запись и смена пароля", Icons.Default.Person, ProfileRoute)
}
