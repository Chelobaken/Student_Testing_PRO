# Каталог сущностей

В проекте 35 JPA Entity.

## Authentication и security

- `User` — учётная запись.
- `Person` — персональные данные человека.
- `Role` — системная роль.
- `Permission` — право.
- `UserRole` — связь User ↔ Role.
- `UserPermission` — прямое право User.
- `RolePermission` — permission роли.
- `RefreshToken` — refresh-session state.

## Корпоративная структура

- `Department`
- `Team`
- `Skill`
- `DepartmentSkill`
- `DepartmentMembership`
- `TeamMembership`
- `SkillMembership`

## Нагрузка наставников

- `MentoringLoadType`
- `SkillMembershipLoadType`
- `MentoringAssignment`
- `MentoringAssignmentEnrollment`
- `ArticleAssignment`
- `EmployeeArticleProgress`

## Курсы и статьи

- `CourseTemplate`
- `CourseVersion`
- `Article`
- `ArticleMaterial`
- `ArticleAssessmentLink`
- `Topic`

## Тестирование

- `Test`
- `AssessmentAssignment`
- `AssessmentAttempt`
- `AssessmentQuestionSelectionRule`
- `Question`
- `QuestionOption`
- `QuestionResponse`
- `SelectedOption`

`Result` не является отдельной Entity; результаты вычисляются из тестового домена и учебного контекста.
