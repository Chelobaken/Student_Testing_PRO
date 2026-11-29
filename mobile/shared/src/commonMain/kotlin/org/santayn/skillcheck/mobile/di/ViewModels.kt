package org.santayn.skillcheck.mobile.di

import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.santayn.skillcheck.mobile.feature.home.HomeViewModel
import org.koin.dsl.module
import org.santayn.skillcheck.mobile.core.session.WorkspaceRole
import org.santayn.skillcheck.mobile.feature.learning.ArticleViewModel
import org.santayn.skillcheck.mobile.feature.learning.SkillDetailsViewModel
import org.santayn.skillcheck.mobile.feature.learning.SkillArticlesViewModel
import org.santayn.skillcheck.mobile.feature.learning.SkillsViewModel
import org.santayn.skillcheck.mobile.feature.profile.ProfileViewModel
import org.santayn.skillcheck.mobile.feature.results.ResultsViewModel
import org.santayn.skillcheck.mobile.feature.assessments.AssessmentViewModel
import org.santayn.skillcheck.mobile.feature.mentor.CourseTemplatesViewModel
import org.santayn.skillcheck.mobile.feature.mentor.ArticleManagementViewModel
import org.santayn.skillcheck.mobile.feature.mentor.QuestionsViewModel
import org.santayn.skillcheck.mobile.feature.mentor.MentorSkillsHolder
import org.santayn.skillcheck.mobile.feature.mentor.AssessmentEditorViewModel
import org.santayn.skillcheck.mobile.feature.mentor.TopicsViewModel
import org.santayn.skillcheck.mobile.feature.mentor.WorkloadViewModel
import org.santayn.skillcheck.mobile.feature.mentor.ReviewViewModel
import org.santayn.skillcheck.mobile.navigation.MentorCoursesRoute
import org.santayn.skillcheck.mobile.navigation.MentorArticlesRoute
import org.santayn.skillcheck.mobile.navigation.MentorQuestionsRoute
import org.santayn.skillcheck.mobile.navigation.MentorAssessmentCreateRoute
import org.santayn.skillcheck.mobile.navigation.MentorTopicsRoute
import org.koin.core.parameter.parametersOf
import org.santayn.skillcheck.mobile.feature.admin.*

val viewModelModule = module {
    viewModelOf(::ProfileViewModel)
    viewModel { (role: WorkspaceRole) -> HomeViewModel(role, get(), get(), get()) }

    // Обучение
    viewModel { (role: WorkspaceRole) -> SkillsViewModel(role, get(), get(), get(), get(), get()) }
    viewModel { (skillId: Int, role: WorkspaceRole) -> SkillDetailsViewModel(skillId, role, get(), get()) }
    viewModel { (skillId: Int) -> SkillArticlesViewModel(skillId, get()) }
    viewModel { (articleId: Int) -> ArticleViewModel(articleId, get(), get()) }
    viewModel { (assessmentId: Int, assignmentId: Int) -> AssessmentViewModel(assessmentId, assignmentId, get(), get(), get(), get()) }
    viewModel { (role: WorkspaceRole) -> ResultsViewModel(role, get(), get(), get()) }

    // Наставник
    factory { (role: WorkspaceRole) -> MentorSkillsHolder(role, get(), get(), get(), get(), get(), get()) }
    viewModel { (route: MentorTopicsRoute, role: WorkspaceRole) ->
        TopicsViewModel(route.skillId, get { parametersOf(role) }, get(), get())
    }
    viewModel { (route: MentorQuestionsRoute, role: WorkspaceRole) ->
        QuestionsViewModel(route, get { parametersOf(role) }, get(), get(), get(), get())
    }
    viewModel { (route: MentorAssessmentCreateRoute, role: WorkspaceRole) ->
        AssessmentEditorViewModel(route, get { parametersOf(role) }, get(), get(), get(), get(), get(), get())
    }
    viewModel { (route: MentorArticlesRoute, role: WorkspaceRole) ->
        ArticleManagementViewModel(route, get { parametersOf(role) }, get(), get(), get(), get(), get(), get())
    }
    viewModel { (route: MentorCoursesRoute, role: WorkspaceRole) ->
        CourseTemplatesViewModel(route, get { parametersOf(role) }, get(), get(), get(), get(), get())
    }
    viewModelOf(::WorkloadViewModel)
    viewModelOf(::ReviewViewModel)

    // Администратор
    viewModelOf(::DepartmentsViewModel)
    viewModelOf(::SkillsAdminViewModel)
    viewModelOf(::TeamsViewModel)
    viewModelOf(::DepartmentSkillsViewModel)
    viewModelOf(::MentorSkillsViewModel)
    viewModelOf(::MentoringAssignmentsViewModel)
    viewModelOf(::UsersViewModel)
    viewModelOf(::RolesViewModel)
    viewModelOf(::BackupsViewModel)
}
