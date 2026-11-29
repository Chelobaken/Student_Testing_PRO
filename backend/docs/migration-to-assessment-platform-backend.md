# Migration To AssessmentPlatformBackend

## Goal

`AssessmentPlatformBackend` is the source of truth for the current database model and the target application behavior. The Spring Boot code under `src` still uses the older model, so migration must be done in vertical slices instead of direct table renames.

## Current State

The Spring Boot application is centered around:

- `User` with embedded profile fields and a single `Role`
- separate `Employee` and `Mentor` entities
- simple join tables such as `team_employee`, `mentor_team`, `mentor_skill`, `test_group`, `test_lecture`
- old test result storage in `employee_answer`

The new .NET model is centered around:

- `Person` as the physical person profile
- `Users`, `Roles`, `Permissions`, `UserRoles`, `RolePermissions`, `UserPermissions`, `RefreshTokens`
- membership tables with history and statuses: `DepartmentMemberships`, `TeamMemberships`, `SkillMemberships`
- mentoring workload: `MentoringLoadTypes`, `SkillMembershipLoadTypes`, `MentoringAssignments`, `MentoringAssignmentEnrollments`
- course content: `CourseTemplates`, `CourseVersions`, `CourseArticles`
- assigned tests and attempts: `Tests`, `AssessmentQuestions`, `QuestionOptions`, `AssessmentAssignments`, `AssessmentAttempts`, `QuestionResponses`, `SelectedOptions`
- assigned articles and progress: `ArticleAssignments`, `EmployeeArticleProgress`

## Important Compatibility Notes

EF Core migrations create PostgreSQL identifiers such as `"Users"`, `"PasswordHash"`, `"PersonId"`. Hibernate must either quote table and column names explicitly or enable globally quoted identifiers for entities that target the new schema.

The old Spring Boot `ddl-auto: update` setting is unsafe for migration work. When the Java code is pointed at the new database, old JPA entities can silently create legacy tables again. Before validating against the new schema, switch to `ddl-auto: validate` or isolate migrated entities behind a separate persistence configuration.

The Java build currently passes with JDK 21. It fails on JDK 25 with the current Lombok version. Use JDK 21 for migration work unless Lombok and compiler settings are updated.

## Migration Slices

### 1. Auth And RBAC

Target tables:

- `Person`
- `Users`
- `Roles`
- `Permissions`
- `UserRoles`
- `RolePermissions`
- `UserPermissions`
- `RefreshTokens`

Required Java changes:

- replace `app_user` mapping with `Users`
- replace `app_role` mapping with `Roles`
- replace one-user-one-role logic with many-to-many user roles
- move `firstName`, `lastName`, `phoneNumber` from `User` to `Person`
- add `isActive`, `personId`, `passwordHash`
- align JWT claims with .NET: skill/user id, login/name, roles, permissions, person id
- add refresh token flow: `login`, `register`, `refresh`, `revoke`, `change-password`, `me`
- keep temporary compatibility methods only while old controllers still compile

### 2. Org Structure

Replace:

- `Employee` and `Mentor` identity usage with `Person`
- `Team_Employee` with `TeamMemberships`
- `Mentor_Team` with `MentoringAssignments` and `MentoringAssignmentEnrollments`
- `Mentor_Skill` with `SkillMemberships` and `SkillMembershipLoadTypes`
- `Skill_Department` with the new skill/department relationship model available through memberships and assignments

This slice should update `EmployeeService`, `MentorService`, `TeamService`, `SkillService`, and all DTOs that expose employee/mentor ids.

### 3. Course And Article Content

Replace:

- `Article` with `CourseArticle`
- direct skill-to-article access with `CourseTemplate -> CourseVersion -> CourseArticle`
- article visibility and assignment logic with `ArticleAssignments`
- progress tracking with `EmployeeArticleProgress`

This slice should update public skill article endpoints and mentor article management endpoints.

### 4. Tests And Results

Replace:

- `Assessment_Team` and `Assessment_Article` with `AssessmentAssignments`
- `Question`, `Question_In_Assessment`, `Question_Assessment_Answer` with `AssessmentQuestions`, `QuestionOptions`, `QuestionResponses`, `SelectedOptions`
- `AnswerResult` / `employee_answer` with `AssessmentAttempts` and response tables

This slice should update test creation, loading, submission, and mentor results endpoints.

## First Implementation Step

Start with auth/RBAC because it is the entry point for all other flows and has the smallest external surface in `AssessmentPlatformBackend`.

Recommended first code change:

1. Add JPA mappings for `Person`, `Users`, `Roles`, `Permissions`, `RefreshTokens`.
2. Update `UserRegisterService`, `JwtService`, `AuthRestController`, `UserRoleService`.
3. Use `/api/v1/*` as the single canonical REST namespace; legacy `/api/*` aliases have been removed.
4. Keep read-only compatibility methods on `User` for old DTOs while the rest of the app is migrated.
5. Run with JDK 21 and `mvnw test`.

## Definition Of Done For Full Migration

- Java app starts against the new database with `ddl-auto: validate`.
- No legacy tables are created by Hibernate.
- Static frontend calls the migrated API contract.
- Auth supports access and refresh tokens.
- Employees and mentors are represented through `Person` plus memberships.
- Tests store attempts and answers in the new normalized tables.
- Build and tests pass on a documented JDK version.
