package org.santayn.skillcheck.web.controller.rest;

import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleAssignment;
import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionOption;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.question.ResponseReview;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.service.ArticleMaterialService;
import org.santayn.skillcheck.service.ArticleAssessmentLinkService;
import org.santayn.skillcheck.service.AssessmentService;
import org.santayn.skillcheck.service.UserRegisterService;
import org.santayn.skillcheck.service.article.ArticleTextExportService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/public/learning")
public class PublicLearningRestController {

    private static final int TEAM_ROLE_EMPLOYEE = 1;
    private static final int ACTIVE_TEAM_MEMBERSHIP_STATUS = 1;
    private static final int ACTIVE_MENTORING_ASSIGNMENT_STATUS = 1;
    private static final int ACTIVE_ARTICLE_ASSIGNMENT_STATUS = 1;

    private final CourseTemplateRepository courseTemplateRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final ArticleAssignmentRepository articleAssignmentRepository;
    private final ArticleRepository articleRepository;
    private final SkillRepository skillRepository;
    private final SkillMembershipRepository skillMembershipRepository;
    private final MentoringAssignmentRepository mentoringAssignmentRepository;
    private final MentoringAssignmentEnrollmentRepository mentoringAssignmentEnrollmentRepository;
    private final AssessmentAssignmentRepository assessmentAssignmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final ArticleAssessmentLinkService articleAssessmentLinkService;
    private final ArticleMaterialService articleMaterialService;
    private final AssessmentService assessmentService;
    private final UserRegisterService userRegisterService;
    private final ArticleTextExportService articleTextExportService;

    public PublicLearningRestController(CourseTemplateRepository courseTemplateRepository,
                                        CourseVersionRepository courseVersionRepository,
                                        TeamMembershipRepository teamMembershipRepository,
                                        ArticleAssignmentRepository articleAssignmentRepository,
                                        ArticleRepository articleRepository,
                                        SkillRepository skillRepository,
                                        SkillMembershipRepository skillMembershipRepository,
                                        MentoringAssignmentRepository mentoringAssignmentRepository,
                                        MentoringAssignmentEnrollmentRepository mentoringAssignmentEnrollmentRepository,
                                        AssessmentAssignmentRepository assessmentAssignmentRepository,
                                        AssessmentRepository assessmentRepository,
                                        QuestionRepository questionRepository,
                                        QuestionOptionRepository questionOptionRepository,
                                        ArticleAssessmentLinkService articleAssessmentLinkService,
                                        ArticleMaterialService articleMaterialService,
                                        AssessmentService assessmentService,
                                        UserRegisterService userRegisterService,
                                        ArticleTextExportService articleTextExportService) {
        this.courseTemplateRepository = courseTemplateRepository;
        this.courseVersionRepository = courseVersionRepository;
        this.teamMembershipRepository = teamMembershipRepository;
        this.articleAssignmentRepository = articleAssignmentRepository;
        this.articleRepository = articleRepository;
        this.skillRepository = skillRepository;
        this.skillMembershipRepository = skillMembershipRepository;
        this.mentoringAssignmentRepository = mentoringAssignmentRepository;
        this.mentoringAssignmentEnrollmentRepository = mentoringAssignmentEnrollmentRepository;
        this.assessmentAssignmentRepository = assessmentAssignmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.questionRepository = questionRepository;
        this.questionOptionRepository = questionOptionRepository;
        this.articleAssessmentLinkService = articleAssessmentLinkService;
        this.articleMaterialService = articleMaterialService;
        this.assessmentService = assessmentService;
        this.userRegisterService = userRegisterService;
        this.articleTextExportService = articleTextExportService;
    }

    @GetMapping("/skills/{skillId}")
    @Transactional(readOnly = true)
    public PublicSkillResponse skill(@PathVariable Integer skillId, Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        requireSkillAccess(context, skillId);
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: " + skillId));
        return new PublicSkillResponse(skill.getId(), skill.getName(), skill.getDescription());
    }

    @GetMapping("/skills/{skillId}/articles")
    @Transactional(readOnly = true)
    public List<PublicArticleResponse> skillArticles(@PathVariable Integer skillId, Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        requireSkillAccess(context, skillId);
        return accessibleArticlesForSkill(context, skillId);
    }

    @GetMapping("/articles/{articleId}")
    @Transactional(readOnly = true)
    public PublicArticleResponse article(@PathVariable Integer articleId, Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        Article article = requireAccessibleArticle(context, articleId);
        return articleResponse(article);
    }

    @GetMapping("/articles/{articleId}/assessments")
    @Transactional
    public List<PublicAssessmentResponse> articleAssessments(@PathVariable Integer articleId, Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        Article article = requireAccessibleArticle(context, articleId);
        LinkedHashMap<Integer, PublicAssessmentResponse> responsesByAssessmentId = new LinkedHashMap<>();
        for (Assessment assessment : linkedAssessmentsForArticle(article)) {
            Optional<AssessmentAssignment> assignment = accessibleAssignmentForLinkedAssessment(context, assessment.getId());
            if (assignment.isEmpty()) {
                articleAssessmentLinkService.ensureArticleAssessmentAvailability(article.getId(), assessment.getId());
                assignment = accessibleAssignmentForLinkedAssessment(context, assessment.getId());
            }
            int attemptsRemaining = assignment
                    .map(value -> assessmentService.attemptsRemaining(value.getId(), context.personId()))
                    .orElse(0);
            boolean canResume = assignment
                    .map(value -> assessmentService.hasInProgressAttempt(value.getId(), context.personId()))
                    .orElse(false);
            boolean available = assignment.isPresent() && (attemptsRemaining > 0 || canResume);
            responsesByAssessmentId.putIfAbsent(
                    assessment.getId(),
                    assessmentResponse(
                            assessment,
                            assignment.map(AssessmentAssignment::getId).orElse(null),
                            available,
                            assignment.isEmpty()
                                    ? "Ассессмент привязан к статье, но сейчас недоступен сотруднику."
                                    : (available ? null : "Доступные попытки исчерпаны."),
                            attemptsRemaining,
                            canResume
                    )
            );
        }
        return responsesByAssessmentId.values().stream().toList();
    }

    @GetMapping("/articles/{articleId}/materials")
    @Transactional(readOnly = true)
    public List<PublicArticleMaterialResponse> articleMaterials(@PathVariable Integer articleId,
                                                                Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        requireAccessibleArticle(context, articleId);
        return articleMaterialService.findByArticleId(articleId)
                .stream()
                .map(this::articleMaterialResponse)
                .toList();
    }

    @GetMapping("/articles/{articleId}/materials/{materialId}/download")
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> downloadArticleMaterial(@PathVariable Integer articleId,
                                                            @PathVariable Integer materialId,
                                                            Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        requireAccessibleArticle(context, articleId);
        ArticleMaterialService.StoredArticleMaterial storedMaterial = articleMaterialService.load(articleId, materialId);
        Resource resource = new FileSystemResource(storedMaterial.path());
        MediaType mediaType = MediaTypeFactory.getMediaType(storedMaterial.material().getFileName())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(storedMaterial.material().getFileName(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .contentType(mediaType)
                .contentLength(storedMaterial.material().getSizeBytes())
                .body(resource);
    }

    /** Текст статьи файлом Word или PDF. */
    @GetMapping("/articles/{articleId}/text/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportArticleText(@PathVariable Integer articleId,
                                                    @RequestParam(defaultValue = "pdf") String format,
                                                    Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        requireAccessibleArticle(context, articleId);
        return ArticleTextExportService.download(articleTextExportService.export(articleId, format));
    }

    @GetMapping("/assessments/{assessmentId}")
    @Transactional(readOnly = true)
    public PublicAssessmentResponse assessment(@PathVariable Integer assessmentId, Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        AssessmentAssignment assignment = activeAccessibleAssignment(context, assessmentId);
        Assessment assessment = assessmentRepository.findById(assignment.getAssessmentId())
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + assignment.getAssessmentId()));
        int attemptsRemaining = assessmentService.attemptsRemaining(assignment.getId(), context.personId());
        boolean canResume = assessmentService.hasInProgressAttempt(assignment.getId(), context.personId());
        boolean available = attemptsRemaining > 0 || canResume;
        return assessmentResponse(
                assessment,
                assignment.getId(),
                available,
                available ? null : "Доступные попытки исчерпаны.",
                attemptsRemaining,
                canResume
        );
    }

    @PostMapping("/assessment-assignments/{assignmentId}/attempts/start")
    @Transactional
    public PublicAssessmentAttemptLoadResponse startAttempt(@PathVariable Integer assignmentId, Authentication authentication) {
        EmployeeLearningContext context = employeeLearningContext(authentication);
        AssessmentAssignment assignment = requireAccessibleAssessmentAssignment(context, assignmentId);
        Assessment assessment = assessmentRepository.findById(assignment.getAssessmentId())
                .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + assignment.getAssessmentId()));
        Integer enrollmentId = findEnrollmentIdForAssessmentAssignment(context, assignment).orElse(null);
        AssessmentService.AssessmentAttemptQuestionSet questionSet = assessmentService.startOrResumeAttemptWithRandomQuestions(
                assignmentId,
                context.personId(),
                enrollmentId
        );
        Integer actualAssignmentId = questionSet.attempt().getAssessmentAssignmentId();
        List<PublicQuestionResponse> questions = questionSet.questions()
                .stream()
                .map(this::questionResponse)
                .toList();
        return new PublicAssessmentAttemptLoadResponse(
                questionSet.attempt().getId(),
                actualAssignmentId,
                assessmentResponse(assessment, actualAssignmentId, true, null,
                        assessmentService.attemptsRemaining(actualAssignmentId, context.personId()), true),
                questions
        );
    }

    @PostMapping("/attempts/{attemptId}/submit")
    @Transactional
    public PublicSubmitResponse submitAttempt(@PathVariable Integer attemptId,
                                              @RequestBody PublicSubmitRequest request,
                                              Authentication authentication) {
        Integer personId = currentPersonId(authentication);
        AssessmentAttempt attempt = assessmentService.getAttempt(attemptId);
        if (!attempt.getPersonId().equals(personId)) {
            throw new AccessDeniedException("Assessment attempt does not belong to current user.");
        }
        if (attempt.getStatus() != 1) {
            throw new IllegalArgumentException("Попытка уже завершена.");
        }

        List<Long> selectedQuestionIds = assessmentService.findResponses(attemptId)
                .stream()
                .map(QuestionResponse::getAssessmentQuestionId)
                .toList();
        if (selectedQuestionIds.isEmpty()) {
            throw new IllegalArgumentException("Assessment attempt has no selected questions: " + attemptId);
        }

        return submitAttemptResponses(attempt, selectedQuestionIds, request);
    }

    private PublicSubmitResponse submitAttemptResponses(AssessmentAttempt attempt,
                                                        List<Long> selectedQuestionIds,
                                                        PublicSubmitRequest request) {
        List<Long> questionIds = request.questionIds() == null ? List.of() : request.questionIds();
        List<String> answers = request.answers() == null ? List.of() : request.answers();
        List<List<Long>> selectedOptions = request.selectedOptionIds() == null ? List.of() : request.selectedOptionIds();
        List<Long> actualQuestionIds = selectedQuestionIds == null ? questionIds : selectedQuestionIds;
        Map<Long, Integer> submittedQuestionIndexes = new LinkedHashMap<>();
        for (int index = 0; index < questionIds.size(); index++) {
            Long questionId = questionIds.get(index);
            if (questionId != null && !submittedQuestionIndexes.containsKey(questionId)) {
                submittedQuestionIndexes.put(questionId, index);
            }
        }

        List<PublicSubmitDetailResponse> details = new ArrayList<>();
        int correctCount = 0;
        int pendingReviewCount = 0;

        for (Long questionId : actualQuestionIds) {
            Integer submittedIndex = submittedQuestionIndexes.get(questionId);
            String answer = submittedIndex != null && submittedIndex < answers.size() ? answers.get(submittedIndex) : null;
            List<Long> selectedIds = submittedIndex != null && submittedIndex < selectedOptions.size() && selectedOptions.get(submittedIndex) != null
                    ? selectedOptions.get(submittedIndex)
                    : List.of();

            Question question = questionRepository.findById(questionId)
                    .orElseThrow(() -> new IllegalArgumentException("Question not found: " + questionId));
            QuestionResponse response = assessmentService.submitResponse(
                    attempt.getId(),
                    questionId,
                    answer,
                    selectedIds
            );
            if (Boolean.TRUE.equals(response.getCorrect())) {
                correctCount++;
            }
            boolean pendingReview = response.reviewStatusOrNone() == ResponseReview.AI_PENDING
                    || response.reviewStatusOrNone() == ResponseReview.NEEDS_MENTOR;
            if (pendingReview) {
                pendingReviewCount++;
            }
            details.add(new PublicSubmitDetailResponse(
                    question.getQuestion(),
                    givenAnswerDisplay(question, answer, selectedIds),
                    null,
                    Boolean.TRUE.equals(response.getCorrect()),
                    pendingReview
            ));
        }

        AssessmentAttempt completed = assessmentService.completeAttempt(attempt.getId());
        return new PublicSubmitResponse(
                attempt.getId(),
                completed.getScore(),
                correctCount,
                actualQuestionIds.size(),
                details,
                pendingReviewCount
        );
    }

    private EmployeeLearningContext employeeLearningContext(Authentication authentication) {
        Integer personId = currentPersonId(authentication);
        List<TeamMembership> memberships = teamMembershipRepository.findByFilters(null, personId, null, true)
                .stream()
                .filter(this::isActiveEmployeeMembership)
                .toList();
        if (memberships.isEmpty()) {
            throw new IllegalArgumentException("Вы не состоите в учебной команде — обратитесь к администратору.");
        }

        LinkedHashMap<Integer, MentoringAssignment> assignmentsById = new LinkedHashMap<>();
        for (TeamMembership membership : memberships) {
            mentoringAssignmentRepository.findByTeamId(membership.getTeamId())
                    .stream()
                    .filter(this::isActiveMentoringAssignment)
                    .forEach(assignment -> assignmentsById.put(assignment.getId(), assignment));
        }

        List<MentoringAssignmentEnrollment> enrollments = new ArrayList<>();
        for (TeamMembership membership : memberships) {
            List<MentoringAssignmentEnrollment> membershipEnrollments = mentoringAssignmentEnrollmentRepository
                    .findByTeamMembershipId(membership.getId())
                    .stream()
                    .filter(this::isActiveEnrollment)
                    .toList();
            enrollments.addAll(membershipEnrollments);
            for (MentoringAssignmentEnrollment enrollment : membershipEnrollments) {
                mentoringAssignmentRepository.findById(enrollment.getMentoringAssignmentId())
                        .filter(this::isActiveMentoringAssignment)
                        .ifPresent(assignment -> assignmentsById.put(assignment.getId(), assignment));
            }
        }

        Map<Integer, SkillMembership> skillMembershipsById = skillMembershipRepository.findAllById(
                        assignmentsById.values()
                                .stream()
                                .map(MentoringAssignment::getSkillMembershipId)
                                .filter(Objects::nonNull)
                                .distinct()
                                .toList()
                ).stream()
                .collect(Collectors.toMap(
                        SkillMembership::getId,
                        membership -> membership,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));

        return new EmployeeLearningContext(
                personId,
                List.copyOf(assignmentsById.values()),
                List.copyOf(enrollments),
                Map.copyOf(assignmentsById),
                Map.copyOf(skillMembershipsById)
        );
    }

    private void requireSkillAccess(EmployeeLearningContext context, Integer skillId) {
        boolean hasAccess = context.assignments()
                .stream()
                .map(assignment -> skillIdOf(context, assignment))
                .anyMatch(skillId::equals);
        if (!hasAccess) {
            throw new AccessDeniedException("Навык вам не назначен.");
        }
    }

    private Article requireAccessibleArticle(EmployeeLearningContext context, Integer articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));
        if (!hasArticleAccess(context, article)) {
            throw new AccessDeniedException("Статья вам не назначена.");
        }
        return article;
    }

    private AssessmentAssignment requireAccessibleAssessmentAssignment(EmployeeLearningContext context, Integer assignmentId) {
        AssessmentAssignment assignment = assessmentAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment assignment not found: " + assignmentId));
        if (!hasAssessmentAssignmentAccess(context, assignment)) {
            throw new AccessDeniedException("Ассессмент вам не назначен.");
        }
        return assignment;
    }

    private List<PublicArticleResponse> accessibleArticlesForSkill(EmployeeLearningContext context, Integer skillId) {
        LinkedHashMap<Integer, Article> articlesById = new LinkedHashMap<>();
        for (MentoringAssignment assignment : context.assignments()) {
            if (!skillId.equals(skillIdOf(context, assignment))) {
                continue;
            }

            List<ArticleAssignment> articleAssignments = activeArticleAssignments(assignment.getId());
            if (!articleAssignments.isEmpty()) {
                for (ArticleAssignment articleAssignment : articleAssignments) {
                    articleRepository.findById(articleAssignment.getCourseArticleId())
                            .filter(article -> skillId.equals(skillIdOfArticle(article)))
                            .ifPresent(article -> articlesById.put(article.getId(), article));
                }
                continue;
            }

            if (assignment.getCourseVersionId() != null) {
                articleRepository.findByCourseVersionIdOrderByOrdinalAsc(assignment.getCourseVersionId())
                        .forEach(article -> articlesById.put(article.getId(), article));
                continue;
            }

            if (assignment.getSkillMembershipId() != null) {
                articleRepository.findBySkillMembershipIdOrderByOrdinalAsc(assignment.getSkillMembershipId())
                        .forEach(article -> articlesById.put(article.getId(), article));
                continue;
            }

            Integer mentorPersonId = mentorPersonIdOf(context, assignment);
            for (CourseVersion version : publishedCourseVersionsForSkill(skillId, mentorPersonId)) {
                articleRepository.findByCourseVersionIdOrderByOrdinalAsc(version.getId())
                        .forEach(article -> articlesById.put(article.getId(), article));
            }
        }

        return articlesById.values()
                .stream()
                .map(this::articleResponse)
                .sorted(Comparator.comparing(PublicArticleResponse::courseName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(PublicArticleResponse::versionNumber)
                        .thenComparing(PublicArticleResponse::ordinal))
                .toList();
    }

    private boolean hasArticleAccess(EmployeeLearningContext context, Article article) {
        return context.assignments()
                .stream()
                .anyMatch(assignment -> assignmentGrantsArticle(context, assignment, article));
    }

    private List<Assessment> linkedAssessmentsForArticle(Article article) {
        LinkedHashMap<Integer, Assessment> assessmentsById = new LinkedHashMap<>();
        if (article.getLinkedAssessmentId() != null) {
            assessmentRepository.findById(article.getLinkedAssessmentId())
                    .ifPresent(assessment -> assessmentsById.put(assessment.getId(), assessment));
        }
        for (Assessment assessment : articleAssessmentLinkService.findAssessmentsByArticleId(article.getId())) {
            assessmentsById.putIfAbsent(assessment.getId(), assessment);
        }
        return assessmentsById.values().stream().toList();
    }

    private boolean assignmentGrantsArticle(EmployeeLearningContext context, MentoringAssignment assignment, Article article) {
        Integer assignmentSkillId = skillIdOf(context, assignment);
        Integer articleSkillId = skillIdOfArticle(article);
        if (!Objects.equals(assignmentSkillId, articleSkillId)) {
            return false;
        }

        List<ArticleAssignment> articleAssignments = activeArticleAssignments(assignment.getId());
        if (!articleAssignments.isEmpty()) {
            return articleAssignments.stream()
                    .anyMatch(item -> Objects.equals(item.getCourseArticleId(), article.getId()));
        }

        if (assignment.getCourseVersionId() != null) {
            return article.getCourseVersionId() != null
                    && Objects.equals(assignment.getCourseVersionId(), article.getCourseVersionId());
        }

        if (article.getSkillMembershipId() != null) {
            return Objects.equals(assignment.getSkillMembershipId(), article.getSkillMembershipId());
        }

        return publishedCourseVersionIdsForSkill(
                articleSkillId,
                mentorPersonIdOf(context, assignment)
        ).contains(article.getCourseVersionId());
    }

    private boolean hasAssessmentAssignmentAccess(EmployeeLearningContext context, AssessmentAssignment assignment) {
        Instant now = Instant.now();
        if (!isActive(assignment, now)) {
            return false;
        }
        if (assignment.getMentoringAssignmentId() != null) {
            return context.assignmentsById().containsKey(assignment.getMentoringAssignmentId());
        }
        if (assignment.getCourseArticleId() != null) {
            return articleRepository.findById(assignment.getCourseArticleId())
                    .map(article -> hasArticleAccess(context, article))
                    .orElse(false);
        }
        if (assignment.getCourseVersionId() != null) {
            Integer skillId = skillIdForCourseVersion(assignment.getCourseVersionId());
            return context.assignments()
                    .stream()
                    .filter(mentoringAssignment -> Objects.equals(skillIdOf(context, mentoringAssignment), skillId))
                    .anyMatch(mentoringAssignment -> {
                        if (mentoringAssignment.getCourseVersionId() != null) {
                            return Objects.equals(mentoringAssignment.getCourseVersionId(), assignment.getCourseVersionId());
                        }
                        return publishedCourseVersionIdsForSkill(
                                skillId,
                                mentorPersonIdOf(context, mentoringAssignment)
                        ).contains(assignment.getCourseVersionId());
                    });
        }
        return false;
    }

    private AssessmentAssignment activeAccessibleAssignment(EmployeeLearningContext context, Integer assessmentId) {
        return assessmentAssignmentRepository.findByAssessmentId(assessmentId)
                .stream()
                .filter(assignment -> hasAssessmentAssignmentAccess(context, assignment))
                .min(Comparator.comparing(AssessmentAssignment::getAvailableUntilUtc))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Active assessment assignment was not found for current employee and assessment: " + assessmentId
                ));
    }

    private Optional<AssessmentAssignment> accessibleAssignmentForLinkedAssessment(EmployeeLearningContext context, Integer assessmentId) {
        return assessmentAssignmentRepository.findByAssessmentId(assessmentId)
                .stream()
                .filter(assignment -> hasAssessmentAssignmentAccess(context, assignment))
                .min(Comparator.comparing(AssessmentAssignment::getAvailableUntilUtc));
    }

    private Optional<Integer> findEnrollmentIdForAssessmentAssignment(EmployeeLearningContext context, AssessmentAssignment assignment) {
        return context.enrollments()
                .stream()
                .filter(enrollment -> enrollmentMatchesAssessmentAssignment(context, enrollment, assignment))
                .map(MentoringAssignmentEnrollment::getId)
                .min(Integer::compareTo);
    }

    private boolean enrollmentMatchesAssessmentAssignment(EmployeeLearningContext context,
                                                    MentoringAssignmentEnrollment enrollment,
                                                    AssessmentAssignment assignment) {
        MentoringAssignment mentoringAssignment = context.assignmentsById().get(enrollment.getMentoringAssignmentId());
        if (mentoringAssignment == null) {
            return false;
        }

        if (assignment.getMentoringAssignmentId() != null) {
            return Objects.equals(enrollment.getMentoringAssignmentId(), assignment.getMentoringAssignmentId());
        }
        if (assignment.getCourseArticleId() != null) {
            return articleRepository.findById(assignment.getCourseArticleId())
                    .map(article -> assignmentGrantsArticle(context, mentoringAssignment, article))
                    .orElse(false);
        }
        if (assignment.getCourseVersionId() != null) {
            Integer assignmentSkillId = skillIdOf(context, mentoringAssignment);
            Integer courseVersionSkillId = skillIdForCourseVersion(assignment.getCourseVersionId());
            if (!Objects.equals(assignmentSkillId, courseVersionSkillId)) {
                return false;
            }
            if (mentoringAssignment.getCourseVersionId() != null) {
                return Objects.equals(mentoringAssignment.getCourseVersionId(), assignment.getCourseVersionId());
            }
            return publishedCourseVersionIdsForSkill(
                    courseVersionSkillId,
                    mentorPersonIdOf(context, mentoringAssignment)
            ).contains(assignment.getCourseVersionId());
        }
        return false;
    }

    private Integer skillIdOf(EmployeeLearningContext context, MentoringAssignment assignment) {
        SkillMembership membership = context.skillMembershipsById().get(assignment.getSkillMembershipId());
        return membership == null ? null : membership.getSkillId();
    }

    private Integer mentorPersonIdOf(EmployeeLearningContext context, MentoringAssignment assignment) {
        SkillMembership membership = context.skillMembershipsById().get(assignment.getSkillMembershipId());
        return membership == null ? null : membership.getPersonId();
    }

    private Integer skillIdOfArticle(Article article) {
        if (article.getSkillId() != null) {
            return article.getSkillId();
        }
        if (article.getCourseVersionId() != null) {
            return skillIdForCourseVersion(article.getCourseVersionId());
        }
        throw new IllegalArgumentException("Article is not bound to a skill: " + article.getId());
    }

    private Integer skillIdForCourseVersion(Integer courseVersionId) {
        CourseVersion version = courseVersionRepository.findById(courseVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + courseVersionId));
        CourseTemplate template = courseTemplateRepository.findById(version.getCourseTemplateId())
                .orElseThrow(() -> new IllegalArgumentException("Course template not found: " + version.getCourseTemplateId()));
        return template.getSkillId();
    }

    private List<CourseVersion> publishedCourseVersionsForSkill(Integer skillId, Integer authorPersonId) {
        if (skillId == null || authorPersonId == null) {
            return List.of();
        }
        List<CourseVersion> versions = new ArrayList<>();
        for (CourseTemplate template : courseTemplateRepository.findByFilters(skillId, authorPersonId, false)) {
            courseVersionRepository.findByCourseTemplateIdOrderByVersionNumberDesc(template.getId())
                    .stream()
                    .filter(CourseVersion::isPublished)
                    .forEach(versions::add);
        }
        return versions;
    }

    private Set<Integer> publishedCourseVersionIdsForSkill(Integer skillId, Integer authorPersonId) {
        return publishedCourseVersionsForSkill(skillId, authorPersonId)
                .stream()
                .map(CourseVersion::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private List<ArticleAssignment> activeArticleAssignments(Integer mentoringAssignmentId) {
        Instant now = Instant.now();
        return articleAssignmentRepository.findByMentoringAssignmentId(mentoringAssignmentId)
                .stream()
                .filter(assignment -> assignment.getStatus() == ACTIVE_ARTICLE_ASSIGNMENT_STATUS)
                .filter(assignment -> assignment.getAvailableFromUtc() == null || !now.isBefore(assignment.getAvailableFromUtc()))
                .filter(assignment -> assignment.getClosedAtUtc() == null || now.isBefore(assignment.getClosedAtUtc()))
                .toList();
    }

    private boolean isActiveEmployeeMembership(TeamMembership membership) {
        return membership.getRole() == TEAM_ROLE_EMPLOYEE
                && membership.getStatus() == ACTIVE_TEAM_MEMBERSHIP_STATUS
                && membership.getRemovedAtUtc() == null;
    }

    private boolean isActiveMentoringAssignment(MentoringAssignment assignment) {
        return assignment.getStatus() == ACTIVE_MENTORING_ASSIGNMENT_STATUS;
    }

    private boolean isActiveEnrollment(MentoringAssignmentEnrollment enrollment) {
        return enrollment.getRemovedAtUtc() == null
                && (enrollment.getStatus() == 1 || enrollment.getStatus() == 2);
    }

    private PublicArticleResponse articleResponse(Article article) {
        if (article.getCourseVersionId() == null) {
            Integer skillId = skillIdOfArticle(article);
            Skill skill = skillRepository.findById(skillId)
                    .orElseThrow(() -> new IllegalArgumentException("Skill not found: " + skillId));
            return new PublicArticleResponse(
                    article.getId(),
                    null,
                    skillId,
                    null,
                    skill.getName(),
                    null,
                    0,
                    null,
                    article.getOrdinal(),
                    article.getTitle(),
                    article.getDescription(),
                    article.getContentFolderKey(),
                    article.getContentFolderKey(),
                    article.isPublicVisible(),
                    article.getBody()
            );
        }

        CourseVersion version = courseVersionRepository.findById(article.getCourseVersionId())
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + article.getCourseVersionId()));
        CourseTemplate template = courseTemplateRepository.findById(version.getCourseTemplateId())
                .orElseThrow(() -> new IllegalArgumentException("Course template not found: " + version.getCourseTemplateId()));
        return new PublicArticleResponse(
                article.getId(),
                article.getCourseVersionId(),
                template.getSkillId(),
                template.getId(),
                template.getName(),
                version.getId(),
                version.getVersionNumber(),
                version.getTitle(),
                article.getOrdinal(),
                article.getTitle(),
                article.getDescription(),
                article.getContentFolderKey(),
                article.getContentFolderKey(),
                article.isPublicVisible(),
                article.getBody()
        );
    }

    private PublicAssessmentResponse assessmentResponse(Assessment assessment,
                                            Integer assignmentId,
                                            boolean available,
                                            String statusMessage,
                                            int attemptsRemaining,
                                            boolean canResume) {
        return new PublicAssessmentResponse(
                assessment.getId(),
                assignmentId,
                assessment.getTitle(),
                assessment.getDescription(),
                assessment.getDuration() == null ? null : assessment.getDuration().toString(),
                assessment.getAttemptsAllowed(),
                assessment.getQuestionCount(),
                available,
                statusMessage,
                attemptsRemaining,
                canResume
        );
    }

    private PublicAssessmentResponse assessmentResponse(Assessment assessment, Integer assignmentId) {
        return assessmentResponse(assessment, assignmentId, true, null, assessment.getAttemptsAllowed(), false);
    }

    private PublicArticleMaterialResponse articleMaterialResponse(ArticleMaterial material) {
        return new PublicArticleMaterialResponse(
                material.getId(),
                material.getFileName(),
                material.getContentType(),
                material.getSizeBytes(),
                material.getUploadedAtUtc()
        );
    }

    private PublicQuestionResponse questionResponse(Question question) {
        List<PublicQuestionOptionResponse> options = questionOptionRepository.findByAssessmentQuestionIdOrderByOrdinalAsc(question.getId())
                .stream()
                .map(option -> new PublicQuestionOptionResponse(option.getId(), option.getText(), option.getOrdinal()))
                .toList();
        List<QuestionTypeSupport.MatchingPair> matchingPairs = QuestionTypeSupport.parseMatchingPairs(question.getCorrectAnswer());
        List<PublicQuestionMatchingPromptResponse> matchingPrompts = matchingPairs.stream()
                .map(pair -> new PublicQuestionMatchingPromptResponse(pair.ordinal(), pair.left()))
                .toList();
        List<String> matchingOptions = matchingPairs.stream()
                .map(QuestionTypeSupport.MatchingPair::right)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(matchingOptions);
        return new PublicQuestionResponse(
                question.getId(),
                question.getType(),
                question.getQuestion(),
                question.getQuestion(),
                question.getPoints(),
                question.getOrdinal(),
                options,
                matchingPrompts,
                List.copyOf(matchingOptions)
        );
    }

    private static boolean isActive(AssessmentAssignment assignment, Instant now) {
        return assignment.getStatus() == 2
                && !now.isBefore(assignment.getAvailableFromUtc())
                && now.isBefore(assignment.getAvailableUntilUtc());
    }

    private String givenAnswerDisplay(Question question, String answer, List<Long> selectedOptionIds) {
        if (QuestionTypeSupport.isMatching(question.getType())) {
            String display = QuestionTypeSupport.displaySubmittedMatchingPairs(question.getCorrectAnswer(), answer);
            return display.isBlank() ? null : display;
        }
        List<QuestionOption> selectedOptions = questionOptionRepository.findAllById(
                selectedOptionIds == null ? Set.of() : selectedOptionIds.stream()
                                                       .filter(Objects::nonNull)
                                                       .collect(Collectors.toCollection(LinkedHashSet::new))
        );
        if (!selectedOptions.isEmpty()) {
            return selectedOptions.stream()
                    .sorted(Comparator.comparing(QuestionOption::getOrdinal))
                    .map(QuestionOption::getText)
                    .collect(Collectors.joining(", "));
        }
        return answer == null || answer.isBlank() ? null : answer.trim();
    }

    private Integer currentPersonId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new BadCredentialsException("Authentication is required.");
        }
        Integer personId = userRegisterService.currentUser(authentication.getName()).personId();
        if (personId == null) {
            throw new IllegalArgumentException("Current user is not bound to a person.");
        }
        return personId;
    }

    private record EmployeeLearningContext(Integer personId,
                                          List<MentoringAssignment> assignments,
                                          List<MentoringAssignmentEnrollment> enrollments,
                                          Map<Integer, MentoringAssignment> assignmentsById,
                                          Map<Integer, SkillMembership> skillMembershipsById) {
    }

    public record PublicArticleResponse(Integer id,
                                        Integer courseVersionId,
                                        Integer skillId,
                                        Integer courseTemplateId,
                                        String courseName,
                                        Integer versionId,
                                        int versionNumber,
                                        String versionTitle,
                                        int ordinal,
                                        String title,
                                        String description,
                                        String content,
                                        String contentFolderKey,
                                        boolean publicVisible,
                                        String body) {
    }

    public record PublicSkillResponse(Integer id, String name, String description) {
    }

    public record PublicAssessmentResponse(Integer id,
                                     Integer assignmentId,
                                     String title,
                                     String description,
                                     String duration,
                                     int attemptsAllowed,
                                     int questionCount,
                                     boolean available,
                                     String statusMessage,
                                     int attemptsRemaining,
                                     boolean canResume) {
    }

    public record PublicArticleMaterialResponse(Integer id,
                                                String fileName,
                                                String contentType,
                                                long sizeBytes,
                                                Instant uploadedAtUtc) {
    }

    public record PublicAssessmentAttemptLoadResponse(Integer attemptId,
                                                Integer assignmentId,
                                                PublicAssessmentResponse assessment,
                                                List<PublicQuestionResponse> questions) {
    }

    public record PublicQuestionResponse(Long id,
                                         int type,
                                         String text,
                                         String question,
                                         BigDecimal points,
                                         int ordinal,
                                         List<PublicQuestionOptionResponse> options,
                                         List<PublicQuestionMatchingPromptResponse> matchingPrompts,
                                         List<String> matchingOptions) {
    }

    public record PublicQuestionOptionResponse(Long id, String text, int ordinal) {
    }

    public record PublicQuestionMatchingPromptResponse(int ordinal, String text) {
    }

    public record PublicSubmitRequest(List<Long> questionIds,
                                      List<String> answers,
                                      List<List<Long>> selectedOptionIds) {
    }

    /** pendingReviewCount — сколько ответов ещё проверяет ИИ или наставник: балл предварительный. */
    public record PublicSubmitResponse(Integer attemptId,
                                       BigDecimal score,
                                       int correctCount,
                                       int totalCount,
                                       List<PublicSubmitDetailResponse> details,
                                       int pendingReviewCount) {
    }

    public record PublicSubmitDetailResponse(String questionText,
                                             String givenAnswer,
                                             String correctAnswer,
                                             boolean correct,
                                             boolean pendingReview) {
    }
}
