package org.santayn.skillcheck.mobile.data.api

import io.ktor.http.HttpMethod
import org.santayn.skillcheck.mobile.core.network.ApiClient
import org.santayn.skillcheck.mobile.core.network.ApiTimeouts
import kotlinx.io.RawSink
import org.santayn.skillcheck.mobile.core.network.DownloadedFile
import org.santayn.skillcheck.mobile.core.network.UploadFile
import org.santayn.skillcheck.mobile.data.model.*

/*
 * API-классы — один к одному с frontend/src/api (файлы *.api.js).
 * Все пути относительно базового адреса `/api/v1`.
 */

class DepartmentsApi(private val api: ApiClient) {
    suspend fun getAll(): List<DepartmentDto> = api.get("/departments")
    suspend fun getById(id: Int): DepartmentDto = api.get("/departments/$id")
    suspend fun create(request: DepartmentRequest): DepartmentDto = api.post("/departments", request)
    suspend fun update(id: Int, request: DepartmentRequest): DepartmentDto = api.put("/departments/$id", request)
    suspend fun remove(id: Int) = api.delete("/departments/$id")
    suspend fun getSkills(id: Int): List<SkillDto> = api.get("/departments/$id/skills")
    suspend fun addSkill(departmentId: Int, skillId: Int): Unit = api.postEmpty("/departments/$departmentId/skills/$skillId")
    suspend fun removeSkill(departmentId: Int, skillId: Int) = api.delete("/departments/$departmentId/skills/$skillId")
}

class TeamsApi(private val api: ApiClient) {
    suspend fun getAll(departmentId: Int? = null): List<TeamDto> = api.get("/teams", mapOf("departmentId" to departmentId))
    suspend fun getById(id: Int): TeamDto = api.get("/teams/$id")
    suspend fun create(request: TeamRequest): TeamDto = api.post("/teams", request)
    suspend fun update(id: Int, request: TeamRequest): TeamDto = api.put("/teams/$id", request)
    suspend fun remove(id: Int) = api.delete("/teams/$id")
}

class SkillsApi(private val api: ApiClient) {
    suspend fun getAll(departmentId: Int? = null): List<SkillDto> = api.get("/skills", mapOf("departmentId" to departmentId))
    suspend fun getById(id: Int): SkillDto = api.get("/skills/$id")
    suspend fun create(request: SkillRequest): SkillDto = api.post("/skills", request)
    suspend fun update(id: Int, request: SkillRequest): SkillDto = api.put("/skills/$id", request)
    suspend fun remove(id: Int) = api.delete("/skills/$id")
}

class UsersApi(private val api: ApiClient) {
    suspend fun getAll(): List<UserDto> = api.get("/users")
    suspend fun getPeople(role: String? = null): List<PersonDto> = api.get("/users/people", mapOf("role" to role))
    suspend fun getPerson(personId: Int): PersonDto = api.get("/users/people/$personId")
    suspend fun createPerson(request: PersonRequest): PersonDto = api.post("/users/people", request)
    suspend fun updatePerson(personId: Int, request: PersonRequest): PersonDto = api.put("/users/people/$personId", request)
    suspend fun updateRoles(userId: Int, roleIds: List<Int>): UserDto = api.put("/users/$userId/roles", UserRolesRequest(roleIds))
    suspend fun updatePersonBinding(userId: Int, personId: Int?): Unit = api.put("/users/$userId/person", UserPersonRequest(personId))
    suspend fun setActive(userId: Int, active: Boolean): UserDto = api.put("/users/$userId/active", UserActiveRequest(active))
}

class RolesApi(private val api: ApiClient) {
    suspend fun getAll(): List<RoleDto> = api.get("/roles")
    suspend fun create(request: RoleRequest): RoleDto = api.post("/roles", request)
    suspend fun getPermissions(): List<PermissionDto> = api.get("/roles/permissions")
    suspend fun createPermission(request: PermissionRequest): PermissionDto = api.post("/roles/permissions", request)
    suspend fun setPermissions(roleId: Int, permissionIds: List<Int>): RoleDto =
        api.put("/roles/$roleId/permissions", RolePermissionsRequest(permissionIds))
}

class MembershipsApi(private val api: ApiClient) {
    suspend fun getTeamMemberships(
        teamId: Int? = null,
        personId: Int? = null,
        status: Int? = null,
        activeOnly: Boolean = true,
    ): List<MembershipDto> = api.get(
        "/memberships/teams",
        mapOf("teamId" to teamId, "personId" to personId, "status" to status, "activeOnly" to activeOnly),
    )

    suspend fun addPersonToTeam(teamId: Int, request: MembershipRequest): MembershipDto =
        api.post("/memberships/teams/$teamId", request)

    suspend fun updateTeamMembershipStatus(membershipId: Int, status: Int): MembershipDto =
        api.put("/memberships/teams/memberships/$membershipId/status", MembershipStatusRequest(status))

    suspend fun getSkillMemberships(
        skillId: Int? = null,
        personId: Int? = null,
        status: Int? = null,
        activeOnly: Boolean = true,
    ): List<MembershipDto> = api.get(
        "/memberships/skills",
        mapOf("skillId" to skillId, "personId" to personId, "status" to status, "activeOnly" to activeOnly),
    )

    suspend fun getSkillMembership(membershipId: Int): MembershipDto =
        api.get("/memberships/skills/memberships/$membershipId")

    suspend fun addPersonToSkill(skillId: Int, request: MembershipRequest): MembershipDto =
        api.post("/memberships/skills/$skillId", request)

    suspend fun updateSkillMembershipStatus(membershipId: Int, status: Int): MembershipDto =
        api.put("/memberships/skills/memberships/$membershipId/status", MembershipStatusRequest(status))

    suspend fun updateSkillMembership(membershipId: Int, request: MembershipUpdateRequest): MembershipDto =
        api.put("/memberships/skills/memberships/$membershipId", request)
}

class MentoringApi(private val api: ApiClient) {
    suspend fun getAssignments(
        teamId: Int? = null,
        skillMembershipId: Int? = null,
        departmentId: Int? = null,
        loadTypeId: Int? = null,
        level: Int? = null,
        period: Int? = null,
        planYear: Int? = null,
        status: Int? = null,
    ): List<MentoringAssignmentDto> = api.get(
        "/mentoring/assignments",
        mapOf(
            "teamId" to teamId,
            "skillMembershipId" to skillMembershipId,
            "departmentId" to departmentId,
            "loadTypeId" to loadTypeId,
            "level" to level,
            "period" to period,
            "planYear" to planYear,
            "status" to status,
        ),
    )

    suspend fun getAssignment(id: Int): MentoringAssignmentDto = api.get("/mentoring/assignments/$id")
    suspend fun getArticleAssignments(mentoringAssignmentId: Int): List<ArticleAssignmentDto> =
        api.get("/mentoring/article-assignments", mapOf("mentoringAssignmentId" to mentoringAssignmentId))
    suspend fun createAssignment(request: MentoringAssignmentRequest): MentoringAssignmentDto =
        api.post("/mentoring/assignments", request)

    suspend fun updateAssignment(id: Int, request: MentoringAssignmentRequest): MentoringAssignmentDto =
        api.put("/mentoring/assignments/$id", request)

    suspend fun getEnrollments(
        mentoringAssignmentId: Int? = null,
        teamMembershipId: Int? = null,
        teamId: Int? = null,
        status: Int? = null,
    ): List<EnrollmentDto> = api.get(
        "/mentoring/enrollments",
        mapOf(
            "mentoringAssignmentId" to mentoringAssignmentId,
            "teamMembershipId" to teamMembershipId,
            "teamId" to teamId,
            "status" to status,
        ),
    )

    suspend fun getLoadTypes(): List<LoadTypeDto> = api.get("/mentoring/load-types")
    suspend fun createLoadType(request: LoadTypeRequest): LoadTypeDto = api.post("/mentoring/load-types", request)
    suspend fun updateLoadType(id: Int, request: LoadTypeRequest): LoadTypeDto = api.put("/mentoring/load-types/$id", request)
    suspend fun addLoadTypeToSkillMembership(skillMembershipId: Int, loadTypeId: Int): Unit =
        api.post("/mentoring/skill-memberships/$skillMembershipId/load-types", SkillLoadTypeRequest(loadTypeId))
}

class CoursesApi(private val api: ApiClient) {
    suspend fun getTemplates(skillId: Int? = null): List<CourseTemplateDto> =
        api.get("/courses/templates", mapOf("skillId" to skillId))

    suspend fun createTemplate(request: CourseTemplateRequest): CourseTemplateDto = api.post("/courses/templates", request)
    suspend fun updateTemplate(id: Int, request: CourseTemplateRequest): CourseTemplateDto =
        api.put("/courses/templates/$id", request)

    suspend fun removeTemplate(id: Int) = api.delete("/courses/templates/$id")
    suspend fun getVersions(templateId: Int): List<CourseVersionDto> = api.get("/courses/templates/$templateId/versions")
    suspend fun getVersion(versionId: Int): CourseVersionDto = api.get("/courses/versions/$versionId")
    suspend fun createVersion(templateId: Int, request: CourseVersionRequest): CourseVersionDto =
        api.post("/courses/templates/$templateId/versions", request)

    suspend fun updateVersion(versionId: Int, request: CourseVersionUpdateRequest): CourseVersionDto =
        api.put("/courses/versions/$versionId", request)

    suspend fun publishVersion(versionId: Int): CourseVersionDto = api.putEmpty("/courses/versions/$versionId/publish")
    suspend fun unpublishVersion(versionId: Int): CourseVersionDto = api.putEmpty("/courses/versions/$versionId/unpublish")
}

class ArticlesApi(private val api: ApiClient) {
    suspend fun getAll(skillId: Int? = null, skillMembershipId: Int? = null, courseVersionId: Int? = null): List<ArticleDto> =
        api.get(
            "/articles",
            mapOf("skillId" to skillId, "skillMembershipId" to skillMembershipId, "courseVersionId" to courseVersionId),
        )

    suspend fun create(request: ArticleRequest): ArticleDto = api.post("/articles", request)
    suspend fun update(id: Int, request: ArticleRequest): ArticleDto = api.put("/articles/$id", request)
    suspend fun remove(id: Int) = api.delete("/articles/$id")
    suspend fun getAssessments(articleId: Int): List<AssessmentDto> = api.get("/articles/$articleId/assessments")
    suspend fun setAssessments(articleId: Int, assessmentIds: List<Int>): List<AssessmentDto> =
        api.put("/articles/$articleId/assessments", ArticleAssessmentsRequest(assessmentIds))

    suspend fun getMaterials(articleId: Int): List<ArticleMaterialDto> = api.get("/articles/$articleId/materials")
    suspend fun uploadMaterials(articleId: Int, files: List<UploadFile>): List<ArticleMaterialDto> =
        api.postMultipart("/articles/$articleId/materials", "files", files)

    suspend fun downloadMaterial(articleId: Int, materialId: Int, fallbackName: String): DownloadedFile =
        api.download("/articles/$articleId/materials/$materialId/download", fallbackName = fallbackName)

    suspend fun removeMaterial(articleId: Int, materialId: Int) = api.delete("/articles/$articleId/materials/$materialId")
}

class TopicsApi(private val api: ApiClient) {
    suspend fun getAll(skillId: Int? = null, courseArticleId: Int? = null, skillMembershipId: Int? = null): List<TopicDto> =
        api.get(
            "/topics",
            mapOf("skillId" to skillId, "courseArticleId" to courseArticleId, "skillMembershipId" to skillMembershipId),
        )

    suspend fun getOne(id: Int): TopicDto = api.get("/topics/$id")
    suspend fun create(request: TopicRequest): TopicDto = api.post("/topics", request)
    suspend fun update(id: Int, request: TopicRequest): TopicDto = api.put("/topics/$id", request)
    suspend fun remove(id: Int) = api.delete("/topics/$id")
}

class QuestionsApi(private val api: ApiClient) {
    suspend fun getAll(assessmentId: Int? = null, topicId: Int? = null): List<QuestionDto> =
        api.get("/questions", mapOf("assessmentId" to assessmentId, "topicId" to topicId))

    suspend fun create(request: QuestionRequest): QuestionDto = api.post("/questions", request)
    suspend fun update(id: Long, request: QuestionUpdateRequest): QuestionDto = api.put("/questions/$id", request)
    suspend fun updateActive(id: Long, active: Boolean): QuestionDto = api.put("/questions/$id/active", QuestionActiveRequest(active))
    suspend fun getOptions(questionId: Long): List<QuestionOptionDto> = api.get("/questions/$questionId/options")
    suspend fun createOption(questionId: Long, request: OptionRequest): QuestionOptionDto =
        api.post("/questions/$questionId/options", request)

    suspend fun updateOption(optionId: Long, request: OptionRequest): QuestionOptionDto =
        api.put("/questions/options/$optionId", request)

    suspend fun importFile(file: UploadFile, topicId: Int?): QuestionImportResponse =
        api.postMultipart("/questions/import", "file", listOf(file), mapOf("topicId" to topicId))
}

class AssessmentsApi(private val api: ApiClient) {
    suspend fun getAll(skillId: Int? = null): List<AssessmentDto> = api.get("/assessments", mapOf("skillId" to skillId))
    suspend fun create(request: AssessmentRequest): AssessmentDto = api.post("/assessments", request)
    suspend fun delete(id: Int) = api.delete("/assessments/$id")
    suspend fun createAssignments(assessmentId: Int, request: AssessmentAssignmentRequest): AssessmentAssignmentDto =
        api.post("/assessments/$assessmentId/assignments", request)
}

class LearningApi(private val api: ApiClient) {
    suspend fun getSkill(skillId: Int): PublicSkillDto = api.get("/public/learning/skills/$skillId")
    suspend fun getSkillArticles(skillId: Int): List<PublicArticleDto> =
        api.get("/public/learning/skills/$skillId/articles")

    suspend fun getArticle(articleId: Int): PublicArticleDto = api.get("/public/learning/articles/$articleId")
    suspend fun getArticleMaterials(articleId: Int): List<PublicMaterialDto> =
        api.get("/public/learning/articles/$articleId/materials")

    suspend fun getArticleAssessments(articleId: Int): List<PublicAssessmentDto> = api.get("/public/learning/articles/$articleId/assessments")
    suspend fun startAttempt(assignmentId: Int): AttemptLoadDto =
        api.postEmpty("/public/learning/assessment-assignments/$assignmentId/attempts/start")

    suspend fun submitAttempt(attemptId: Int, request: SubmitAttemptRequest): SubmitAttemptResponse =
        api.post("/public/learning/attempts/$attemptId/submit", request, ApiTimeouts.SUBMIT_ATTEMPT_MS)

    suspend fun downloadMaterial(articleId: Int, materialId: Int, fallbackName: String): DownloadedFile =
        api.download("/public/learning/articles/$articleId/materials/$materialId/download", fallbackName = fallbackName)

    /** Текст статьи в формате docx или pdf. */
    suspend fun exportArticleText(articleId: Int, format: String): DownloadedFile =
        api.download("/public/learning/articles/$articleId/text/export?format=$format", fallbackName = "article.$format")

    /** Потоковое скачивание материала в файл (видео и другие большие файлы). */
    suspend fun downloadMaterialTo(
        articleId: Int,
        materialId: Int,
        fallbackName: String,
        open: suspend (String) -> RawSink,
        onProgress: (Float?) -> Unit,
    ): String = api.downloadTo(
        "/public/learning/articles/$articleId/materials/$materialId/download",
        fallbackName,
        open,
        onProgress,
    )
}

class ResultsApi(private val api: ApiClient) {
    suspend fun getEmployeeSkills(): List<ResultSkillDto> = api.get("/results/employee/skills")
    suspend fun getMentorSkills(): List<ResultSkillDto> = api.get("/results/mentor/skills")
    suspend fun getMentorArticles(skillId: Int): List<ResultArticleDto> =
        api.get("/results/mentor/articles", mapOf("skillId" to skillId))

    suspend fun getMentorAssessments(articleId: Int): List<ResultAssessmentDto> =
        api.get("/results/mentor/assessments", mapOf("articleId" to articleId))

    suspend fun getMentorTeams(assessmentId: Int): List<ResultTeamDto> =
        api.get("/results/mentor/teams", mapOf("assessmentId" to assessmentId))

    suspend fun getMentorEmployees(teamId: Int): List<ResultPersonDto> =
        api.get("/results/mentor/employees", mapOf("teamId" to teamId))

    suspend fun getMentorData(
        skillId: Int? = null,
        articleId: Int? = null,
        assessmentId: Int? = null,
        teamId: Int? = null,
        employeeId: Int? = null,
    ): ResultDataDto = api.get(
        "/results/mentor/data",
        mapOf(
            "skillId" to skillId, "articleId" to articleId, "assessmentId" to assessmentId,
            "teamId" to teamId, "employeeId" to employeeId,
        ),
    )

    suspend fun getEmployeeData(skillId: Int? = null, assessmentId: Int? = null): ResultDataDto =
        api.get("/results/employee/data", mapOf("skillId" to skillId, "assessmentId" to assessmentId))

    /** Очередь «Проверка ответов»: status — needs_mentor | ai_pending | ai_graded | mentor_confirmed | all. */
    suspend fun getReviewQueue(status: String): ReviewQueueDto =
        api.get("/results/mentor/review", mapOf("status" to status))

    suspend fun gradeResponse(responseId: Long, awardedPoints: Double, comment: String?): ReviewItemDto =
        api.put("/results/mentor/responses/$responseId/grade", GradeResponseRequest(awardedPoints, comment))

    suspend fun acceptResponse(responseId: Long): ReviewItemDto =
        api.postEmpty("/results/mentor/responses/$responseId/accept")

    suspend fun regradeResponse(responseId: Long): ReviewItemDto =
        api.postEmpty("/results/mentor/responses/$responseId/ai-regrade")
}

class DatabaseBackupsApi(private val api: ApiClient) {
    suspend fun create(): DownloadedFile =
        api.download("/admin/database-backups", method = HttpMethod.Post, fallbackName = "skill-check-database-backup.sql")

    suspend fun restore(file: UploadFile): RestoreResultDto =
        api.postMultipart("/admin/database-backups/restore", "file", listOf(file))
}

/** ИИ для наставника: статус, фоновые задачи, подсказка критериев, распознавание сканов статей. */
class AiApi(private val api: ApiClient) {
    suspend fun getStatus(): AiStatusDto = api.get("/ai/status")

    suspend fun getJob(jobId: Long): AiJobDto = api.get("/ai/jobs/$jobId")

    suspend fun suggestCriteria(question: String, correctAnswer: String?, points: Double?): CriteriaSuggestionDto =
        api.post(
            "/ai/questions/criteria-suggestion",
            CriteriaSuggestionRequest(question, correctAnswer, points),
            ApiTimeouts.SUBMIT_ATTEMPT_MS,
        )

    suspend fun scanArticle(files: List<UploadFile>, articleId: Int?, attachOriginals: Boolean): AiJobDto =
        api.postMultipart(
            "/ai/article-scans",
            "files",
            files,
            mapOf("articleId" to articleId, "attachOriginals" to attachOriginals),
        )
}