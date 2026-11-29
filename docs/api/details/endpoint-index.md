# Полный индекс endpoint'ов

Таблица построена по фактическим Spring controller mappings текущей версии проекта. Колонка **Frontend** показывает прямое наличие соответствующего маршрута в `frontend/src/api/*.js`; отсутствие frontend-модуля не означает, что endpoint не используется другими клиентами или не нужен backend.

| Метод | Маршрут | Назначение | Доступ | HTTP | Backend handler | Frontend |
|---|---|---|---|---:|---|---|
| `POST` | `/api/v1/admin/database-backups` | Создать и скачать SQL-резервную копию БД | ADMIN | `200` | `AdminDatabaseBackupRestController.createBackup` | `databaseBackups.api.js` |
| `POST` | `/api/v1/admin/database-backups/restore` | Восстановить БД из SQL-файла | ADMIN | `200` | `AdminDatabaseBackupRestController.restoreBackup` | `databaseBackups.api.js` |
| `POST` | `/api/v1/auth/login` | Выполнить вход и получить пару access/refresh token | Anonymous | `200` | `AuthRestController.login` | `auth.api.js` |
| `POST` | `/api/v1/auth/register` | Зарегистрировать учётную запись | Anonymous | `201` | `AuthRestController.register` | `auth.api.js` |
| `POST` | `/api/v1/auth/refresh` | Обновить пару токенов | Anonymous | `200` | `AuthRestController.refresh` | `auth.api.js` |
| `POST` | `/api/v1/auth/revoke` | Отозвать refresh token | Authenticated | `204` | `AuthRestController.revoke` | `auth.api.js` |
| `POST` | `/api/v1/auth/change-password` | Изменить пароль текущего пользователя | Authenticated | `204` | `AuthRestController.changePassword` | `auth.api.js` |
| `GET` | `/api/v1/auth/me` | Получить сведения о текущем пользователе | Authenticated | `200` | `AuthRestController.me` | `auth.api.js` |
| `GET` | `/api/v1/courses/templates` | Получить шаблоны курсов | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.templates` | `courses.api.js` |
| `GET` | `/api/v1/courses/templates/{templateId}` | Получить шаблон курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.template` | — |
| `POST` | `/api/v1/courses/templates` | Создать шаблон курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.createTemplate` | `courses.api.js` |
| `PUT` | `/api/v1/courses/templates/{templateId}` | Изменить шаблон курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.updateTemplate` | `courses.api.js` |
| `DELETE` | `/api/v1/courses/templates/{templateId}` | Удалить шаблон курса | MENTOR / ADMIN + courses.manage/ownership | `204` | `CourseRestController.deleteTemplate` | `courses.api.js` |
| `PUT` | `/api/v1/courses/versions/{versionId}/publish` | Опубликовать версию курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.publishVersion` | `courses.api.js` |
| `PUT` | `/api/v1/courses/versions/{versionId}/unpublish` | Снять публикацию версии курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.unpublishVersion` | `courses.api.js` |
| `GET` | `/api/v1/courses/templates/{templateId}/versions` | Получить версии шаблона | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.versions` | `courses.api.js` |
| `GET` | `/api/v1/courses/versions/{versionId}` | Получить версию курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.version` | — |
| `POST` | `/api/v1/courses/templates/{templateId}/versions` | Создать версию курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.createVersion` | `courses.api.js` |
| `PUT` | `/api/v1/courses/versions/{versionId}` | Изменить версию курса | MENTOR / ADMIN + courses.manage/ownership | `200` | `CourseRestController.updateVersion` | `courses.api.js` |
| `GET` | `/api/v1/departments` | Получить список ресурсов | Authenticated read / ADMIN or org.manage write | `200` | `DepartmentRestController.all` | `departments.api.js` |
| `GET` | `/api/v1/departments/{id}` | Получить ресурс по идентификатору | Authenticated read / ADMIN or org.manage write | `200` | `DepartmentRestController.one` | `departments.api.js` |
| `GET` | `/api/v1/departments/{id}/skills` | Получить связанные навыки | Authenticated read / ADMIN or org.manage write | `200` | `DepartmentRestController.skills` | `departments.api.js` |
| `POST` | `/api/v1/departments` | Создать ресурс | Authenticated read / ADMIN or org.manage write | `200` | `DepartmentRestController.create` | `departments.api.js` |
| `PUT` | `/api/v1/departments/{id}` | Изменить ресурс | Authenticated read / ADMIN or org.manage write | `200` | `DepartmentRestController.update` | `departments.api.js` |
| `DELETE` | `/api/v1/departments/{id}` | Удалить ресурс | Authenticated read / ADMIN or org.manage write | `204` | `DepartmentRestController.delete` | `departments.api.js` |
| `POST` | `/api/v1/departments/{departmentId}/skills/{skillId}` | Связать департамент и навык | Authenticated read / ADMIN or org.manage write | `204` | `DepartmentRestController.linkSkill` | `departments.api.js` |
| `DELETE` | `/api/v1/departments/{departmentId}/skills/{skillId}` | Удалить связь департамента и навыка | Authenticated read / ADMIN or org.manage write | `204` | `DepartmentRestController.unlinkSkill` | `departments.api.js` |
| `GET` | `/api/v1/teams` | Получить список ресурсов | Authenticated read / ADMIN or org.manage write | `200` | `TeamRestController.all` | `teams.api.js` |
| `GET` | `/api/v1/teams/{id}` | Получить ресурс по идентификатору | Authenticated read / ADMIN or org.manage write | `200` | `TeamRestController.one` | `teams.api.js` |
| `POST` | `/api/v1/teams` | Создать ресурс | Authenticated read / ADMIN or org.manage write | `200` | `TeamRestController.create` | `teams.api.js` |
| `PUT` | `/api/v1/teams/{id}` | Изменить ресурс | Authenticated read / ADMIN or org.manage write | `200` | `TeamRestController.update` | `teams.api.js` |
| `DELETE` | `/api/v1/teams/{id}` | Удалить ресурс | Authenticated read / ADMIN or org.manage write | `204` | `TeamRestController.delete` | `teams.api.js` |
| `GET` | `/api/v1/articles/{id}/assessments` | Получить ассессменты, связанные со статьёй | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleContentRestController.linkedAssessments` | `articles.api.js` |
| `PUT` | `/api/v1/articles/{id}/assessments` | Заменить набор связанных ассессментов | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleContentRestController.replaceLinkedAssessments` | `articles.api.js` |
| `GET` | `/api/v1/articles/{articleId}/materials` | Получить материалы статьи | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleContentRestController.materials` | `articles.api.js` |
| `POST` | `/api/v1/articles/{articleId}/materials` | Загрузить материалы статьи | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleContentRestController.uploadMaterials` | `articles.api.js` |
| `DELETE` | `/api/v1/articles/{articleId}/materials/{materialId}` | Удалить материал статьи | MENTOR / ADMIN + courses.manage/ownership | `204` | `ArticleContentRestController.deleteMaterial` | `articles.api.js` |
| `GET` | `/api/v1/articles/{articleId}/materials/{materialId}/download` | Скачать материал статьи | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleContentRestController.downloadMaterial` | `articles.api.js` |
| `GET` | `/api/v1/articles` | Получить список ресурсов | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleRestController.all` | `articles.api.js` |
| `GET` | `/api/v1/articles/{id}` | Получить ресурс по идентификатору | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleRestController.one` | — |
| `POST` | `/api/v1/articles` | Создать ресурс | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleRestController.create` | `articles.api.js` |
| `PUT` | `/api/v1/articles/{id}` | Изменить ресурс | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleRestController.update` | `articles.api.js` |
| `PUT` | `/api/v1/articles/{id}/linked-test` | Изменить legacy-связь статьи с ассессментом | MENTOR / ADMIN + courses.manage/ownership | `200` | `ArticleRestController.updateLinkedAssessment` | — |
| `DELETE` | `/api/v1/articles/{id}` | Удалить ресурс | MENTOR / ADMIN + courses.manage/ownership | `204` | `ArticleRestController.delete` | `articles.api.js` |
| `GET` | `/api/v1/status` | Проверить состояние backend | Anonymous | `200` | `MainRestController.status` | — |
| `GET` | `/api/v1/status/readiness` | Проверить готовность backend и БД | Anonymous | `200` | `MainRestController.readiness` | — |
| `GET` | `/api/v1/memberships/departments` | Получить membership департаментов | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.departmentMembers` | — |
| `GET` | `/api/v1/memberships/departments/{departmentId}` | Получить участников департамента | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.departmentMembersByDepartment` | — |
| `GET` | `/api/v1/memberships/departments/memberships/{membershipId}` | Получить membership департамента | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.departmentMembership` | — |
| `POST` | `/api/v1/memberships/departments/{departmentId}` | Добавить человека на департамент | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.addDepartmentMember` | — |
| `PUT` | `/api/v1/memberships/departments/memberships/{membershipId}/status` | Изменить статус membership департамента | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.updateDepartmentMembershipStatus` | — |
| `PUT` | `/api/v1/memberships/departments/memberships/{membershipId}` | Изменить membership департамента | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.updateDepartmentMembership` | — |
| `GET` | `/api/v1/memberships/teams` | Получить membership учебных команд | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.teamMembers` | `memberships.api.js` |
| `POST` | `/api/v1/memberships/teams/{teamId}` | Добавить человека в команду | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.addTeamMember` | `memberships.api.js` |
| `GET` | `/api/v1/memberships/teams/{teamId}` | Получить membership учебных команд | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.teamMembers` | — |
| `GET` | `/api/v1/memberships/teams/memberships/{membershipId}` | Получить membership команды | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.teamMembership` | — |
| `PUT` | `/api/v1/memberships/teams/memberships/{membershipId}/status` | Изменить статус membership команды | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.updateTeamMembershipStatus` | `memberships.api.js` |
| `PUT` | `/api/v1/memberships/teams/memberships/{membershipId}` | Изменить membership команды | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.updateTeamMembership` | — |
| `GET` | `/api/v1/memberships/skills` | Получить membership навыков | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.skillMembers` | `memberships.api.js` |
| `GET` | `/api/v1/memberships/skills/{skillId}` | Получить участников навыка | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.skillMembersBySkill` | — |
| `GET` | `/api/v1/memberships/skills/memberships/{membershipId}` | Получить membership навыка | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.skillMembership` | `memberships.api.js` |
| `POST` | `/api/v1/memberships/skills/{skillId}` | Добавить человека к навыку | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.addSkillMember` | `memberships.api.js` |
| `PUT` | `/api/v1/memberships/skills/memberships/{membershipId}/status` | Изменить статус membership навыка | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.updateSkillMembershipStatus` | `memberships.api.js` |
| `PUT` | `/api/v1/memberships/skills/memberships/{membershipId}` | Изменить membership навыка | Authenticated read / ADMIN-authority write | `200` | `MembershipRestController.updateSkillMembership` | `memberships.api.js` |
| `GET` | `/api/v1/public/learning/skills/{skillId}` | Получить доступный сотруднику навык | Authenticated + employee context | `200` | `PublicLearningRestController.skill` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/skills/{skillId}/articles` | Получить статьи навыка сотрудника | Authenticated + employee context | `200` | `PublicLearningRestController.skillArticles` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}` | Получить статью сотрудника | Authenticated + employee context | `200` | `PublicLearningRestController.article` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}/assessments` | Получить ассессменты статьи и их доступность | Authenticated + employee context | `200` | `PublicLearningRestController.articleAssessments` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}/materials` | Получить материалы статьи | Authenticated + employee context | `200` | `PublicLearningRestController.articleMaterials` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}/materials/{materialId}/download` | Скачать материал статьи | Authenticated + employee context | `200` | `PublicLearningRestController.downloadArticleMaterial` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/assessments/{assessmentId}` | Получить публичные метаданные ассессмента без старта попытки | Authenticated + employee context | `200` | `PublicLearningRestController.test` | — |
| `POST` | `/api/v1/public/learning/test-assignments/{assignmentId}/attempts/start` | Начать или продолжить попытку ассессмента | Authenticated + employee context | `200` | `PublicLearningRestController.startAttempt` | `learning.api.js` |
| `POST` | `/api/v1/public/learning/attempts/{attemptId}/submit` | Отправить и завершить попытку | Authenticated + employee context | `200` | `PublicLearningRestController.submitAttempt` | `learning.api.js` |
| `GET` | `/api/v1/questions` | Получить банк вопросов | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.questions` | `questions.api.js` |
| `GET` | `/api/v1/questions/{questionId}` | Получить ресурс по идентификатору | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.one` | — |
| `GET` | `/api/v1/questions/{questionId}/options` | Получить варианты ответа вопроса | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.options` | `questions.api.js` |
| `POST` | `/api/v1/questions/import` | Импортировать вопросы из DOCX | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.importDocx` | `questions.api.js` |
| `POST` | `/api/v1/questions` | Создать ресурс | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.create` | `questions.api.js` |
| `PUT` | `/api/v1/questions/{questionId}` | Изменить ресурс | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.update` | `questions.api.js` |
| `GET` | `/api/v1/questions/options/{optionId}` | Получить вариант ответа | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.option` | `questions.api.js` |
| `POST` | `/api/v1/questions/{questionId}/options` | Добавить вариант ответа | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.addOption` | `questions.api.js` |
| `PUT` | `/api/v1/questions/options/{optionId}` | Изменить вариант ответа | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.updateOption` | `questions.api.js` |
| `PUT` | `/api/v1/questions/{questionId}/active` | Изменить активность ресурса | MENTOR / ADMIN + questions.manage/ownership | `200` | `QuestionUploadRestController.setActive` | `questions.api.js` |
| `GET` | `/api/v1/results/mentor/skills` | Получить навыки для просмотра результатов наставником | MENTOR / ADMIN + tests.manage/object access | `200` | `ResultRestController.mentorSkills` | `results.api.js` |
| `GET` | `/api/v1/results/employee/skills` | Получить навыки с результатами сотрудника | Authenticated + own data | `200` | `ResultRestController.employeeSkills` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/articles` | Получить статьи для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `ResultRestController.articles` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/assessments` | Получить тесты для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `ResultRestController.tests` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/teams` | Получить команды для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `ResultRestController.teams` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/employees` | Получить сотрудников для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `ResultRestController.employees` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/data` | Получить результаты наставника/администратора | MENTOR / ADMIN + tests.manage/object access | `200` | `ResultRestController.data` | `results.api.js` |
| `GET` | `/api/v1/results/employee/data` | Получить собственные результаты сотрудника | Authenticated + own data | `200` | `ResultRestController.employeeData` | `results.api.js` |
| `GET` | `/api/v1/roles` | Получить список ресурсов | ADMIN / roles.manage | `200` | `RoleRestController.all` | `roles.api.js` |
| `POST` | `/api/v1/roles` | Создать ресурс | ADMIN / roles.manage | `200` | `RoleRestController.create` | `roles.api.js` |
| `GET` | `/api/v1/roles/permissions` | Получить permissions | ADMIN / roles.manage | `200` | `RoleRestController.permissions` | `roles.api.js` |
| `POST` | `/api/v1/roles/permissions` | Создать permission | ADMIN / roles.manage | `200` | `RoleRestController.createPermission` | `roles.api.js` |
| `PUT` | `/api/v1/roles/{id}/permissions` | Заменить permissions роли | ADMIN / roles.manage | `200` | `RoleRestController.setRolePermissions` | `roles.api.js` |
| `GET` | `/api/v1/skills` | Получить список ресурсов | Authenticated read / ADMIN or org.manage write | `200` | `SkillRestController.all` | `skills.api.js` |
| `GET` | `/api/v1/skills/{id}` | Получить ресурс по идентификатору | Authenticated read / ADMIN or org.manage write | `200` | `SkillRestController.one` | `skills.api.js` |
| `GET` | `/api/v1/skills/{id}/departments` | Получить связанные департаменты | Authenticated read / ADMIN or org.manage write | `200` | `SkillRestController.departments` | — |
| `POST` | `/api/v1/skills` | Создать ресурс | Authenticated read / ADMIN or org.manage write | `200` | `SkillRestController.create` | `skills.api.js` |
| `PUT` | `/api/v1/skills/{id}` | Изменить ресурс | Authenticated read / ADMIN or org.manage write | `200` | `SkillRestController.update` | `skills.api.js` |
| `DELETE` | `/api/v1/skills/{id}` | Удалить ресурс | Authenticated read / ADMIN or org.manage write | `204` | `SkillRestController.delete` | `skills.api.js` |
| `GET` | `/api/v1/mentoring/load-types` | Получить типы нагрузки наставников | Authenticated + domain access checks | `200` | `MentoringRestController.loadTypes` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/load-types/{loadTypeId}` | Получить тип нагрузки | Authenticated + domain access checks | `200` | `MentoringRestController.loadType` | — |
| `POST` | `/api/v1/mentoring/load-types` | Создать тип нагрузки | ADMIN-authority write | `200` | `MentoringRestController.createLoadType` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/load-types/{loadTypeId}` | Изменить тип нагрузки | ADMIN-authority write | `200` | `MentoringRestController.updateLoadType` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/skill-load-types` | Получить типы нагрузки membership навыка | Authenticated + domain access checks | `200` | `MentoringRestController.getSkillLoadTypes` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/skill-memberships/{skillMembershipId}/load-types` | Назначить тип нагрузки предметному membership | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.addSkillLoadType` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/skill-load-types/{skillLoadTypeId}/status` | Изменить статус типа нагрузки membership | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.updateSkillLoadTypeStatus` | — |
| `PUT` | `/api/v1/mentoring/skill-load-types/{skillLoadTypeId}` | Изменить связь типа нагрузки | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.updateSkillLoadType` | — |
| `GET` | `/api/v1/mentoring/assignments` | Получить учебные/тестовые назначения | Authenticated + domain access checks | `200` | `MentoringRestController.assignments` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/assignments/{id}` | Получить назначение | Authenticated + domain access checks | `200` | `MentoringRestController.assignment` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/assignments` | Создать учебное назначение | ADMIN-authority write | `200` | `MentoringRestController.createAssignment` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/assignments/{assignmentId}` | Изменить назначение | ADMIN-authority write | `200` | `MentoringRestController.updateAssignment` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/assignments/{assignmentId}/status` | Изменить статус назначения | ADMIN-authority write | `200` | `MentoringRestController.updateAssignmentStatus` | — |
| `GET` | `/api/v1/mentoring/enrollments` | Получить enrollment сотрудников | Authenticated + domain access checks | `200` | `MentoringRestController.enrollments` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/assignments/{assignmentId}/enrollments` | Добавить enrollment | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.enroll` | — |
| `PUT` | `/api/v1/mentoring/enrollments/{enrollmentId}/status` | Изменить статус enrollment | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.updateEnrollmentStatus` | — |
| `GET` | `/api/v1/mentoring/article-assignments` | Получить назначения статей | Authenticated + domain access checks | `200` | `MentoringRestController.articleAssignments` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/assignments/{assignmentId}/article-assignments` | Назначить статью | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.assignArticle` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/article-assignments/{articleAssignmentId}` | Изменить назначение статьи | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.updateArticleAssignment` | — |
| `PUT` | `/api/v1/mentoring/article-assignments/{articleAssignmentId}/status` | Изменить статус назначения статьи | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.updateArticleAssignmentStatus` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/article-progress` | Получить прогресс статей | Authenticated + domain access checks | `200` | `MentoringRestController.progress` | — |
| `POST` | `/api/v1/mentoring/article-assignments/{articleAssignmentId}/progress` | Обновить прогресс статьи | MENTOR / ADMIN + mentoring.manage/object access | `200` | `MentoringRestController.updateProgress` | — |
| `GET` | `/api/v1/assessments` | Получить список ресурсов | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.all` | `tests.api.js` |
| `GET` | `/api/v1/assessments/{id}` | Получить ресурс по идентификатору | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.one` | — |
| `POST` | `/api/v1/assessments` | Создать ресурс | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.create` | `tests.api.js` |
| `PUT` | `/api/v1/assessments/{id}` | Изменить ресурс | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.update` | — |
| `DELETE` | `/api/v1/assessments/{id}` | Удалить ресурс | MENTOR / ADMIN + tests.manage/ownership | `204` | `AssessmentRestController.delete` | `tests.api.js` |
| `GET` | `/api/v1/assessments/{assessmentId}/selection-rules` | Получить правила отбора вопросов | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.selectionRules` | — |
| `PUT` | `/api/v1/assessments/{assessmentId}/selection-rules` | Заменить правила отбора вопросов | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.replaceSelectionRules` | — |
| `GET` | `/api/v1/assessments/assignments` | Получить учебные/тестовые назначения | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.assignments` | — |
| `GET` | `/api/v1/assessments/assignments/{assignmentId}` | Получить назначение | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.assignment` | — |
| `POST` | `/api/v1/assessments/{assessmentId}/assignments` | Создать назначение теста | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.assign` | `tests.api.js` |
| `PUT` | `/api/v1/assessments/assignments/{assignmentId}` | Изменить назначение | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.updateAssignment` | — |
| `PUT` | `/api/v1/assessments/assignments/{assignmentId}/status` | Изменить статус назначения | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.updateAssignmentStatus` | — |
| `GET` | `/api/v1/assessments/attempts` | Получить попытки тестов | MENTOR / ADMIN + tests.manage/ownership | `200` | `AssessmentRestController.attempts` | — |
| `GET` | `/api/v1/assessments/attempts/{attemptId}` | Получить попытку | Administrative authority | `200` | `AssessmentRestController.attempt` | — |
| `POST` | `/api/v1/assessments/assignments/{assignmentId}/attempts` | Начать или продолжить попытку ассессмента | Administrative authority | `200` | `AssessmentRestController.startAttempt` | — |
| `GET` | `/api/v1/assessments/attempts/{attemptId}/responses` | Получить ответы попытки | Administrative authority | `200` | `AssessmentRestController.responses` | — |
| `POST` | `/api/v1/assessments/attempts/{attemptId}/responses` | Сохранить ответ попытки | Administrative authority | `200` | `AssessmentRestController.submitResponse` | — |
| `GET` | `/api/v1/assessments/responses/{responseId}/selected-options` | Получить выбранные варианты ответа | Administrative authority | `200` | `AssessmentRestController.selectedOptions` | — |
| `POST` | `/api/v1/assessments/attempts/{attemptId}/complete` | Завершить попытку | Administrative authority | `200` | `AssessmentRestController.completeAttempt` | — |
| `GET` | `/api/v1/topics` | Получить список ресурсов | MENTOR / ADMIN + questions.manage/ownership | `200` | `TopicRestController.all` | `topics.api.js` |
| `GET` | `/api/v1/topics/{id}` | Получить ресурс по идентификатору | MENTOR / ADMIN + questions.manage/ownership | `200` | `TopicRestController.one` | `topics.api.js` |
| `POST` | `/api/v1/topics` | Создать ресурс | MENTOR / ADMIN + questions.manage/ownership | `201` | `TopicRestController.create` | `topics.api.js` |
| `PUT` | `/api/v1/topics/{id}` | Изменить ресурс | MENTOR / ADMIN + questions.manage/ownership | `200` | `TopicRestController.update` | `topics.api.js` |
| `DELETE` | `/api/v1/topics/{id}` | Удалить ресурс | MENTOR / ADMIN + questions.manage/ownership | `204` | `TopicRestController.delete` | `topics.api.js` |
| `GET` | `/api/v1/users` | Получить пользователей | ADMIN / users.read | `200` | `UserProfileRestController.users` | `users.api.js` |
| `GET` | `/api/v1/users/{id}` | Получить пользователя | ADMIN / users.read | `200` | `UserProfileRestController.user` | — |
| `GET` | `/api/v1/users/me` | Получить сведения о текущем пользователе | Authenticated | `200` | `UserProfileRestController.me` | `users.api.js` |
| `GET` | `/api/v1/users/people` | Получить профили Person | ADMIN/MENTOR or people/users permission | `200` | `UserProfileRestController.people` | `users.api.js` |
| `GET` | `/api/v1/users/people/{personId}` | Получить профиль Person | ADMIN/MENTOR or people/users permission | `200` | `UserProfileRestController.person` | `users.api.js` |
| `POST` | `/api/v1/users/people` | Создать профиль Person | ADMIN/MENTOR or people/users permission | `200` | `UserProfileRestController.createPerson` | `users.api.js` |
| `PUT` | `/api/v1/users/people/{personId}` | Изменить профиль Person | ADMIN/MENTOR or people/users permission | `200` | `UserProfileRestController.updatePerson` | `users.api.js` |
| `PUT` | `/api/v1/users/{id}/active` | Изменить активность ресурса | ADMIN / users.write | `200` | `UserProfileRestController.setActive` | `users.api.js` |
| `PUT` | `/api/v1/users/{id}/person` | Привязать User к Person | ADMIN / roles.manage | `204` | `UserProfileRestController.setPersonBinding` | `users.api.js` |
| `PUT` | `/api/v1/users/{id}/roles` | Заменить роли пользователя | ADMIN / roles.manage | `200` | `UserRoleRestController.setRoles` | `users.api.js` |
| `PUT` | `/api/v1/users/{id}/permissions` | Заменить прямые permissions пользователя | ADMIN / roles.manage | `200` | `UserRoleRestController.setPermissions` | — |

## Итог

Текущий backend публикует **159 endpoint'ов**. Frontend объявляет **114 HTTP-вызовов**, и каждый из них сопоставляется с существующим backend route. Остальные backend endpoints включают служебные, расширенные CRUD и низкоуровневые административные операции.
