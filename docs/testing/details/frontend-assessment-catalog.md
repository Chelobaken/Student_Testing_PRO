# Каталог frontend-тестов

Каталог построен по `frontend/src/__tests__`. Колонка **Test declarations** считает объявления `it/test(...)` и `it/test.each(...)`; параметризованный ассессмент во время выполнения может развернуться в несколько runtime cases.

Всего spec-файлов: **166**. Всего деклараций: **740**.

## `admin/`

| Spec | Test declarations |
|---|---:|
| `admin/database-backups/DatabaseBackupLifecycle.spec.js` | 4 |
| `admin/database-backups/DatabaseBackupTechnicalContract.spec.js` | 3 |
| `admin/database-backups/DatabaseBackupUtils.spec.js` | 7 |
| `admin/database-backups/DatabaseBackupWorkspace.spec.js` | 4 |
| `admin/departments/AdminDepartmentsData.spec.js` | 4 |
| `admin/departments/AdminDepartmentsOverlayExemplar.spec.js` | 6 |
| `admin/department-skills/AdminDepartmentSkillsData.spec.js` | 5 |
| `admin/department-skills/AdminDepartmentSkillsWorkspace.spec.js` | 4 |
| `admin/teams/AdminTeamMembersDrawer.spec.js` | 6 |
| `admin/teams/AdminTeamMembersDrawerComponent.spec.js` | 2 |
| `admin/teams/AdminTeamMembersRace.spec.js` | 2 |
| `admin/teams/AdminTeamMembersState.spec.js` | 5 |
| `admin/teams/AdminTeamsData.spec.js` | 5 |
| `admin/teams/AdminTeamsOverlayWorkspace.spec.js` | 6 |
| `admin/roles-permissions/AdminRolePermissionsDrawer.spec.js` | 2 |
| `admin/roles-permissions/AdminRolePermissionsEditor.spec.js` | 3 |
| `admin/roles-permissions/AdminRolesPermissionsData.spec.js` | 6 |
| `admin/roles-permissions/AdminRolesPermissionsMutations.spec.js` | 4 |
| `admin/roles-permissions/AdminRolesPermissionsWorkspace.spec.js` | 4 |
| `admin/skills/AdminSkillsData.spec.js` | 4 |
| `admin/skills/AdminSkillsOverlayWorkspace.spec.js` | 6 |
| `admin/mentor-skills/AdminMentorSkillsData.spec.js` | 5 |
| `admin/mentor-skills/AdminMentorSkillsWorkspace.spec.js` | 5 |
| `admin/mentoring-assignments/AdminLoadTypeManager.spec.js` | 4 |
| `admin/mentoring-assignments/AdminLoadTypeManagerComponent.spec.js` | 2 |
| `admin/mentoring-assignments/AdminMentoringAssignmentDrawer.spec.js` | 3 |
| `admin/mentoring-assignments/AdminMentoringAssignmentEditor.spec.js` | 4 |
| `admin/mentoring-assignments/AdminMentoringAssignmentMutations.spec.js` | 4 |
| `admin/mentoring-assignments/AdminMentoringAssignmentsData.spec.js` | 5 |
| `admin/mentoring-assignments/AdminMentoringWorkloadWorkspace.spec.js` | 6 |
| `admin/mentoring-assignments/MentoringAssignmentMembershipEligibility.spec.js` | 2 |
| `admin/users/AdminPersonCreationFlow.spec.js` | 4 |
| `admin/users/AdminPersonEditingFlow.spec.js` | 6 |
| `admin/users/AdminPersonEditor.spec.js` | 2 |
| `admin/users/AdminPersonEditorState.spec.js` | 4 |
| `admin/users/AdminUserDrawer.spec.js` | 3 |
| `admin/users/AdminUsersData.spec.js` | 5 |
| `admin/users/AdminUsersRolesWorkspace.spec.js` | 6 |
## `architecture/`

| Spec | Test declarations |
|---|---:|
| `architecture/AdminFrontendContext.spec.js` | 4 |
| `architecture/ApiContracts.spec.js` | 18 |
| `architecture/AuthProfileAuditClosure.spec.js` | 3 |
| `architecture/FormLifecycleContract.spec.js` | 3 |
| `architecture/FrontendEnvironmentContract.spec.js` | 1 |
| `architecture/MutationSubmissionGuard.spec.js` | 2 |
| `architecture/RequestLifecycleContract.spec.js` | 7 |
| `architecture/RuntimeErrorConsistency.spec.js` | 3 |
| `architecture/RuntimeResilience.spec.js` | 3 |
| `architecture/StaleContextHardening.spec.js` | 5 |
| `architecture/EmployeeMentorSharedContext.spec.js` | 2 |
| `architecture/MentorMembershipGuard.spec.js` | 4 |
| `architecture/WorkspaceMode.spec.js` | 5 |
## `auth/`

| Spec | Test declarations |
|---|---:|
| `auth/AccountPendingAccess.spec.js` | 3 |
| `auth/AccountPendingNavigationContract.spec.js` | 5 |
| `auth/AuthApiContract.spec.js` | 2 |
| `auth/AuthErrorMessage.spec.js` | 4 |
| `auth/AuthHttpSessionEpoch.spec.js` | 2 |
| `auth/AuthLifecycleHardening.spec.js` | 8 |
| `auth/LoginView.spec.js` | 5 |
| `auth/RegistrationFlowContract.spec.js` | 5 |
## `core/`

| Spec | Test declarations |
|---|---:|
| `core/AbortableRequestGuard.spec.js` | 3 |
| `core/ApiErrorCodeContract.spec.js` | 5 |
| `core/ApiErrorConsistency.spec.js` | 7 |
| `core/ApiErrorPresentation.spec.js` | 6 |
| `core/App.spec.js` | 1 |
| `core/BootstrapFailure.spec.js` | 3 |
| `core/FormErrorLifecycle.spec.js` | 4 |
| `core/LatestRequestGuard.spec.js` | 2 |
## `navigation/`

| Spec | Test declarations |
|---|---:|
| `navigation/AppBreadcrumb.spec.js` | 6 |
| `navigation/AppFooterNavigation.spec.js` | 3 |
| `navigation/AppHeaderNavigation.spec.js` | 3 |
| `navigation/AppSidebarNavigation.spec.js` | 9 |
| `navigation/ContextualNavigationContract.spec.js` | 4 |
| `navigation/HomeNavigationContract.spec.js` | 3 |
| `navigation/NavigationConfig.spec.js` | 15 |
| `navigation/WorkspaceRouteGuard.spec.js` | 6 |
## `profile/`

| Spec | Test declarations |
|---|---:|
| `profile/PasswordChange.spec.js` | 4 |
| `profile/ProfileView.spec.js` | 4 |
## `results/`

| Spec | Test declarations |
|---|---:|
| `results/MultiRoleResultsMode.spec.js` | 2 |
| `results/ResultContracts.spec.js` | 3 |
| `results/ResultScoring.spec.js` | 6 |
| `results/ResultsData.spec.js` | 4 |
| `results/ResultsFilters.spec.js` | 5 |
| `results/ResultsRequestCancellation.spec.js` | 5 |
| `results/ResultsSearchableFilters.spec.js` | 2 |
| `results/EmployeeBestAttemptScoring.spec.js` | 1 |
| `results/EmployeeResultVisibilityContract.spec.js` | 3 |
## `employee/`

| Spec | Test declarations |
|---|---:|
| `employee/AssessmentAnswerProgress.spec.js` | 3 |
| `employee/attempts/AttemptDraft.spec.js` | 4 |
| `employee/attempts/LearningAttemptContract.spec.js` | 3 |
| `employee/attempts/AssessmentAttemptDraft.spec.js` | 4 |
| `employee/attempts/AssessmentAttemptLifecycle.spec.js` | 6 |
| `employee/attempts/AssessmentAttemptReload.spec.js` | 4 |
| `employee/attempts/AssessmentViewDraft.spec.js` | 6 |
| `employee/attempts/AssessmentViewRace.spec.js` | 5 |
| `employee/learning/LearningContextCache.spec.js` | 4 |
| `employee/learning/LearningContextMutationInvalidation.spec.js` | 2 |
| `employee/learning/ArticleDetailsWorkspaceMode.spec.js` | 1 |
| `employee/learning/EmployeeLearningContext.spec.js` | 4 |
| `employee/learning/EmployeeLearningRouterContract.spec.js` | 5 |
| `employee/learning/EmployeeSkillDetailsContract.spec.js` | 4 |
## `mentor/`

| Spec | Test declarations |
|---|---:|
| `mentor/context/MentorSkillSelectionEligibility.spec.js` | 7 |
| `mentor/context/MentorSkillsMembershipState.spec.js` | 4 |
| `mentor/course-templates/CourseTemplateAdminContext.spec.js` | 4 |
| `mentor/course-templates/CourseTemplateEditorDrawers.spec.js` | 3 |
| `mentor/course-templates/CourseTemplateEditors.spec.js` | 4 |
| `mentor/course-templates/CourseTemplateMutations.spec.js` | 8 |
| `mentor/course-templates/CourseTemplatesData.spec.js` | 6 |
| `mentor/course-templates/MentorCourseTemplatesOverlayWorkspace.spec.js` | 7 |
| `mentor/articles/ArticleDelete.spec.js` | 3 |
| `mentor/articles/ArticleDrawerWorkspace.spec.js` | 4 |
| `mentor/articles/ArticleEditorDrawer.spec.js` | 5 |
| `mentor/articles/ArticleManagementData.spec.js` | 5 |
| `mentor/articles/ArticleMaterials.spec.js` | 5 |
| `mentor/articles/ArticleMaterialsManager.spec.js` | 4 |
| `mentor/articles/ArticlePartialCreateRetry.spec.js` | 2 |
| `mentor/articles/ArticleSaveFlow.spec.js` | 8 |
| `mentor/articles/MentorArticlesOverlayWorkspace.spec.js` | 5 |
| `mentor/questions/MatchingQuestionUx.spec.js` | 7 |
| `mentor/questions/QuestionDrawerWorkspace.spec.js` | 7 |
| `mentor/questions/QuestionEditorState.spec.js` | 4 |
| `mentor/questions/QuestionFilters.spec.js` | 5 |
| `mentor/questions/QuestionImport.spec.js` | 7 |
| `mentor/questions/QuestionMutations.spec.js` | 5 |
| `mentor/questions/QuestionOptions.spec.js` | 5 |
| `mentor/questions/QuestionTopicContext.spec.js` | 6 |
| `mentor/questions/QuestionsList.spec.js` | 5 |
| `mentor/questions/MentorQuestionsOverlayWorkspace.spec.js` | 8 |
| `mentor/assessments/AssessmentCreationFlow.spec.js` | 3 |
| `mentor/assessments/AssessmentEditorSaveFlow.spec.js` | 4 |
| `mentor/assessments/AssessmentEditorState.spec.js` | 4 |
| `mentor/assessments/AssessmentEditorUnsavedNavigation.spec.js` | 5 |
| `mentor/assessments/UnsavedNavigationGuard.spec.js` | 5 |
| `mentor/topics/MentorTopicMutations.spec.js` | 5 |
| `mentor/topics/MentorTopicsData.spec.js` | 5 |
| `mentor/topics/MentorTopicsOverlayExemplar.spec.js` | 6 |
| `mentor/workload/MentorWorkloadData.spec.js` | 7 |
| `mentor/workload/MentorWorkloadMembershipContext.spec.js` | 2 |
| `mentor/workload/MentorWorkloadPresentation.spec.js` | 3 |
| `mentor/workload/MentorWorkloadWorkspaceFilters.spec.js` | 5 |
## `ui/`

| Spec | Test declarations |
|---|---:|
| `ui/AccessibilityMetadata.spec.js` | 5 |
| `ui/AccessibilityMetadataContract.spec.js` | 3 |
| `ui/AdminExperienceStage4.spec.js` | 6 |
| `ui/AppRuntimeErrorBoundary.spec.js` | 1 |
| `ui/FinalVisualAccessibilityStage5.spec.js` | 4 |
| `ui/HeaderFooterPolish.spec.js` | 3 |
| `ui/ArticleContentTypography.spec.js` | 5 |
| `ui/LegacyThemeRemoval.spec.js` | 6 |
| `ui/MotionContract.spec.js` | 4 |
| `ui/MotionOverlayContract.spec.js` | 6 |
| `ui/MotionStateRevealContract.spec.js` | 4 |
| `ui/OverlayCrudFoundation.spec.js` | 6 |
| `ui/RouteMotionContract.spec.js` | 5 |
| `ui/ScrollbarContract.spec.js` | 4 |
| `ui/ServicePagesThemeMigration.spec.js` | 3 |
| `ui/EmployeePagesResponsiveLayout.spec.js` | 4 |
| `ui/MentorExperienceStage3.spec.js` | 5 |
| `ui/MentorPagesResponsiveLayout.spec.js` | 6 |
| `ui/MentorSectionFinalUiAudit.spec.js` | 5 |
| `ui/TechnicalIdPresentation.spec.js` | 2 |
| `ui/TypographyFoundation.spec.js` | 3 |
| `ui/UiChoiceControls.spec.js` | 4 |
| `ui/UiFoundation.spec.js` | 3 |
| `ui/UiFoundationComponents.spec.js` | 1 |
| `ui/UiFoundationStage1.spec.js` | 5 |
| `ui/UiMobileResponsiveness.spec.js` | 5 |
| `ui/UiPaletteComponents.spec.js` | 5 |
