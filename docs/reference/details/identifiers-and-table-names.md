# Идентификаторы и таблицы БД

Физические имена таблиц legacy-style и quoted. Нельзя автоматически выводить имя таблицы из имени Java-класса.

| Java Entity | Таблица | ID |
|---|---|---|
| `CourseTemplate` | `CourseTemplates` | Integer |
| `CourseVersion` | `CourseVersions` | Integer |
| `Department` | `Departments` | Integer |
| `DepartmentMembership` | `DepartmentMemberships` | Integer |
| `Team` | `Teams` | Integer |
| `TeamMembership` | `TeamMemberships` | Integer |
| `Article` | `CourseArticles` | Integer |
| `ArticleAssignment` | `ArticleAssignments` | Integer |
| `ArticleMaterial` | `ArticleMaterials` | Integer |
| `ArticleAssessmentLink` | `ArticleAssessmentLinks` | Integer |
| `EmployeeArticleProgress` | `EmployeeArticleProgress` | Integer |
| `Person` | `Person` | Integer |
| `Question` | `AssessmentQuestions` | Long |
| `QuestionOption` | `QuestionOptions` | Long |
| `QuestionResponse` | `QuestionResponses` | Long |
| `SelectedOption` | `SelectedOptions` | Long |
| `Permission` | `Permissions` | Integer |
| `Role` | `Roles` | Integer |
| `RolePermission` | `RolePermissions` | EmbeddedId |
| `UserPermission` | `UserPermissions` | EmbeddedId |
| `UserRole` | `UserRoles` | EmbeddedId |
| `DepartmentSkill` | `DepartmentSkills` | Integer |
| `Skill` | `Skills` | Integer |
| `SkillMembership` | `SkillMemberships` | Integer |
| `SkillMembershipLoadType` | `SkillMembershipLoadTypes` | Integer |
| `MentoringAssignment` | `MentoringAssignments` | Integer |
| `MentoringAssignmentEnrollment` | `MentoringAssignmentEnrollments` | Integer |
| `MentoringLoadType` | `MentoringLoadTypes` | Integer |
| `Test` | `Tests` | Integer |
| `AssessmentAssignment` | `AssessmentAssignments` | Integer |
| `AssessmentAttempt` | `AssessmentAttempts` | Integer |
| `AssessmentQuestionSelectionRule` | `AssessmentQuestionSelectionRules` | Long |
| `Topic` | `ArticleTopics` | Integer |
| `RefreshToken` | `RefreshTokens` | Integer |
| `User` | `Users` | Integer |

Особенно важно: `Person` хранится в таблице `Person`, а не `People`.
