package org.santayn.skillcheck.web.controller.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionOption;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.question.ResponseReview;
import org.santayn.skillcheck.models.question.SelectedOption;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.SelectedOptionRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.service.ArticleAssessmentLinkService;
import org.santayn.skillcheck.service.MentorAssessmentScopeService;
import org.santayn.skillcheck.service.AssessmentService;
import org.santayn.skillcheck.service.TextAnswerEvaluator;
import org.santayn.skillcheck.service.UserRegisterService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/results")
public class ResultRestController {

    private static final int SKILL_ROLE_MENTOR = 1;
    private static final int TEAM_ROLE_EMPLOYEE = 1;
    private static final String TEXT_ANSWER_REVIEW_NOTE =
            "Необходима дополнительная проверка наставника: ответ зачтен по смыслу, но не совпадает с эталоном.";

    private final SkillMembershipRepository skillMembershipRepository;
    private final SkillRepository skillRepository;
    private final CourseTemplateRepository courseTemplateRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final ArticleRepository articleRepository;
    private final AssessmentAssignmentRepository assessmentAssignmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final ArticleAssignmentRepository articleAssignmentRepository;
    private final MentoringAssignmentRepository mentoringAssignmentRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final TeamRepository teamRepository;
    private final PersonRepository personRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final QuestionResponseRepository questionResponseRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final SelectedOptionRepository selectedOptionRepository;
    private final ArticleAssessmentLinkService articleAssessmentLinkService;
    private final AssessmentService assessmentService;
    private final UserRegisterService userRegisterService;
    private final MentorAssessmentScopeService mentorAssessmentScopeService;

    public ResultRestController(SkillMembershipRepository skillMembershipRepository,
                                SkillRepository skillRepository,
                                CourseTemplateRepository courseTemplateRepository,
                                CourseVersionRepository courseVersionRepository,
                                ArticleRepository articleRepository,
                                AssessmentAssignmentRepository assessmentAssignmentRepository,
                                AssessmentRepository assessmentRepository,
                                ArticleAssignmentRepository articleAssignmentRepository,
                                MentoringAssignmentRepository mentoringAssignmentRepository,
                                TeamMembershipRepository teamMembershipRepository,
                                TeamRepository teamRepository,
                                PersonRepository personRepository,
                                AssessmentAttemptRepository assessmentAttemptRepository,
                                QuestionResponseRepository questionResponseRepository,
                                QuestionRepository questionRepository,
                                QuestionOptionRepository questionOptionRepository,
                                SelectedOptionRepository selectedOptionRepository,
                                ArticleAssessmentLinkService articleAssessmentLinkService,
                                AssessmentService assessmentService,
                                UserRegisterService userRegisterService,
                                MentorAssessmentScopeService mentorAssessmentScopeService) {
        this.skillMembershipRepository = skillMembershipRepository;
        this.skillRepository = skillRepository;
        this.courseTemplateRepository = courseTemplateRepository;
        this.courseVersionRepository = courseVersionRepository;
        this.articleRepository = articleRepository;
        this.assessmentAssignmentRepository = assessmentAssignmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.articleAssignmentRepository = articleAssignmentRepository;
        this.mentoringAssignmentRepository = mentoringAssignmentRepository;
        this.teamMembershipRepository = teamMembershipRepository;
        this.teamRepository = teamRepository;
        this.personRepository = personRepository;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
        this.questionResponseRepository = questionResponseRepository;
        this.questionRepository = questionRepository;
        this.questionOptionRepository = questionOptionRepository;
        this.selectedOptionRepository = selectedOptionRepository;
        this.articleAssessmentLinkService = articleAssessmentLinkService;
        this.assessmentService = assessmentService;
        this.userRegisterService = userRegisterService;
        this.mentorAssessmentScopeService = mentorAssessmentScopeService;
    }

    @GetMapping("/mentor/skills")
    @Transactional(readOnly = true)
    public List<ResultSkillResponse> mentorSkills(Authentication authentication) {
        Integer personId = currentPersonId(authentication);
        return skillMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(personId)
                .stream()
                .filter(membership -> membership.getRole() == SKILL_ROLE_MENTOR)
                .map(this::skillResponse)
                .flatMap(Optional::stream)
                .toList();
    }

    @GetMapping("/employee/skills")
    @Transactional(readOnly = true)
    public List<ResultSkillResponse> employeeSkills(Authentication authentication) {
        Integer employeePersonId = currentPersonId(authentication);
        Set<Integer> skillIds = skillIdsForCurrentEmployee(employeePersonId);
        return skillIds.stream()
                .map(skillRepository::findById)
                .flatMap(Optional::stream)
                .map(skill -> new ResultSkillResponse(
                        skill.getId(),
                        skill.getName(),
                        skill.getDescription(),
                        null
                ))
                .toList();
    }

    @GetMapping("/mentor/articles")
    @Transactional(readOnly = true)
    public List<ResultArticleResponse> articles(@RequestParam Integer skillId, Authentication authentication) {
        Integer mentorPersonId = currentPersonId(authentication);
        String skillName = skillRepository.findById(skillId).map(Skill::getName).orElse("Навык");
        return mentorArticles(skillId, mentorPersonId)
                .stream()
                .map(article -> resultArticleResponse(article, skillId, skillName))
                .toList();
    }

    @GetMapping("/mentor/assessments")
    @Transactional(readOnly = true)
    public List<ResultAssessmentResponse> assessments(@RequestParam Integer articleId, Authentication authentication) {
        Integer mentorPersonId = currentPersonId(authentication);
        Article article = articleRepository.findById(articleId).orElse(null);
        if (article == null || !articleOwnedByMentor(article, mentorPersonId)) {
            return List.of();
        }

        Set<Integer> assessmentIds = new LinkedHashSet<>(articleAssessmentLinkService.findAssessmentIdsByArticleId(articleId));
        if (article.getLinkedAssessmentId() != null) {
            assessmentIds.add(article.getLinkedAssessmentId());
        }

        return assessmentIds.stream()
                .map(assessmentRepository::findById)
                .flatMap(Optional::stream)
                .map(this::assessmentResponse)
                .toList();
    }

    @GetMapping("/mentor/teams")
    @Transactional(readOnly = true)
    public List<ResultTeamResponse> teams(@RequestParam Integer assessmentId, Authentication authentication) {
        UserRegisterService.CurrentUser user = currentUser(authentication);
        boolean admin = hasRole(user, "ADMIN");
        Integer mentorPersonId = admin ? null : requireCurrentPersonId(user);
        if (!admin && !mentorAssessmentIds(mentorPersonId).contains(assessmentId)) {
            throw new AccessDeniedException("Assessment does not belong to current mentor.");
        }
        Set<Integer> teamIds = new LinkedHashSet<>();
        for (AssessmentAssignment assessmentAssignment : assessmentAssignmentRepository.findByAssessmentId(assessmentId)) {
            if (assessmentAssignment.getCourseArticleId() != null) {
                articleAssignmentRepository.findByCourseArticleId(assessmentAssignment.getCourseArticleId())
                        .forEach(articleAssignment -> mentoringAssignmentRepository.findById(articleAssignment.getMentoringAssignmentId())
                                .map(MentoringAssignment::getTeamId)
                                .ifPresent(teamIds::add));
            }
            if (assessmentAssignment.getCourseVersionId() != null) {
                mentoringAssignmentRepository.findByFilters(
                                null,
                                null,
                                assessmentAssignment.getCourseVersionId(),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null
                        )
                        .stream()
                        .map(MentoringAssignment::getTeamId)
                        .forEach(teamIds::add);
            }
            assessmentAttemptRepository.findByAssessmentAssignmentId(assessmentAssignment.getId())
                    .stream()
                    .map(AssessmentAttempt::getPersonId)
                    .forEach(personId -> teamMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(personId)
                            .stream()
                            .filter(membership -> membership.getRole() == TEAM_ROLE_EMPLOYEE)
                            .map(TeamMembership::getTeamId)
                            .forEach(teamIds::add));
        }
        if (!admin) {
            teamIds.retainAll(mentorTeamIds(mentorPersonId));
        }
        return teamIds.stream()
                .map(teamRepository::findById)
                .flatMap(Optional::stream)
                .map(team -> new ResultTeamResponse(team.getId(), team.getName(), team.getCode(), team.getDepartmentId()))
                .toList();
    }

    @GetMapping("/mentor/employees")
    @Transactional(readOnly = true)
    public List<ResultPersonResponse> employees(@RequestParam Integer teamId, Authentication authentication) {
        UserRegisterService.CurrentUser user = currentUser(authentication);
        if (!hasRole(user, "ADMIN") && !mentorTeamIds(requireCurrentPersonId(user)).contains(teamId)) {
            throw new AccessDeniedException("Team does not belong to current mentor.");
        }
        return teamMembershipRepository.findByTeamIdAndRemovedAtUtcIsNull(teamId)
                .stream()
                .filter(membership -> membership.getRole() == TEAM_ROLE_EMPLOYEE)
                .map(membership -> personRepository.findById(membership.getPersonId())
                        .map(person -> new ResultPersonResponse(
                                person.getId(),
                                person.getFirstName(),
                                person.getLastName(),
                                fullName(person),
                                person.getEmail()
                        )))
                .flatMap(Optional::stream)
                .toList();
    }

    @GetMapping("/mentor/data")
    @Transactional(readOnly = true)
    public ResultDataResponse data(@RequestParam(required = false) Integer skillId,
                                   @RequestParam(required = false) Integer articleId,
                                   @RequestParam(required = false) Integer assessmentId,
                                   @RequestParam(required = false) Integer teamId,
                                   @RequestParam(required = false) Integer employeeId,
                                   Authentication authentication) {
        UserRegisterService.CurrentUser user = currentUser(authentication);

        boolean admin = hasRole(user, "ADMIN");
        Integer mentorPersonId = admin ? null : requireCurrentPersonId(user);
        if (!admin) {
            requireMentorResultFilters(mentorPersonId, skillId, articleId, assessmentId, teamId, employeeId);
        }
        return buildResultData(
                skillId,
                articleId,
                assessmentId,
                teamId,
                employeeId,
                mentorPersonId,
                true
        );
    }

    @GetMapping("/employee/data")
    @Transactional(readOnly = true)
    public ResultDataResponse employeeData(@RequestParam(required = false) Integer skillId,
                                          @RequestParam(required = false) Integer assessmentId,
                                          Authentication authentication) {
        Integer employeePersonId = currentPersonId(authentication);
        return buildResultData(
                skillId,
                null,
                assessmentId,
                null,
                employeePersonId,
                null,
                false
        );
    }

    private ResultDataResponse buildResultData(Integer skillId,
                                               Integer articleId,
                                               Integer assessmentId,
                                               Integer teamId,
                                               Integer employeeId,
                                               Integer mentorPersonId,
                                               boolean mentorMode) {
        Set<Integer> allowedPersonIds = mentorMode
                ? personIdsForFilter(teamId, employeeId, mentorPersonId)
                : personIdsForCurrentEmployee(employeeId);
        Set<Integer> allowedAssessmentIds = mentorMode
                ? assessmentIdsForFilters(skillId, articleId, assessmentId, mentorPersonId)
                : assessmentIdsForCurrentEmployee(skillId, assessmentId);
        boolean filterByAssessmentContext = mentorMode
                ? mentorPersonId != null || skillId != null || articleId != null || assessmentId != null
                : skillId != null || assessmentId != null;
        Map<Integer, AssessmentAssignment> assignmentCache = new LinkedHashMap<>();
        Map<Integer, String> assessmentNameCache = new LinkedHashMap<>();
        Map<Integer, String> personNameCache = new LinkedHashMap<>();
        Map<Long, Question> questionCache = new LinkedHashMap<>();
        Map<Integer, Boolean> aiFeedbackVisibleCache = new LinkedHashMap<>();
        List<ResultAttemptAggregate> attempts = new ArrayList<>();
        boolean filterByPersonContext = !mentorMode
                || mentorPersonId != null
                || teamId != null
                || employeeId != null;

        for (AssessmentAttempt attempt : assessmentAttemptRepository.findAll()) {
            if (filterByPersonContext && !allowedPersonIds.contains(attempt.getPersonId())) {
                continue;
            }
            if (attempt.getStatus() == 1) {
                continue;
            }

            AssessmentAssignment assignment = assignmentCache.computeIfAbsent(
                    attempt.getAssessmentAssignmentId(),
                    id -> assessmentAssignmentRepository.findById(id).orElse(null)
            );
            if (assignment == null || assignment.getAssessmentId() == null) {
                continue;
            }
            if (filterByAssessmentContext && !allowedAssessmentIds.contains(assignment.getAssessmentId())) {
                continue;
            }

            List<ResultItemResponse> results = new ArrayList<>();
            for (QuestionResponse response : questionResponseRepository.findByAssessmentAttemptIdOrderByIdAsc(attempt.getId())) {
                Question question = questionCache.computeIfAbsent(
                        response.getAssessmentQuestionId(),
                        id -> questionRepository.findById(id).orElse(null)
                );
                if (question == null) {
                    continue;
                }

                boolean showAiFeedback = mentorMode || aiFeedbackVisibleCache.computeIfAbsent(
                        assignment.getAssessmentId(),
                        id -> assessmentRepository.findById(id).map(Assessment::isShowAiFeedback).orElse(false)
                );
                // Пока ответ проверяют, сотрудник не видит предварительных баллов и комментария ИИ:
                // они могут измениться и только сбивают с толку.
                boolean hiddenFromEmployee = !mentorMode && isReviewPending(response);
                results.add(new ResultItemResponse(
                        response.getId(),
                        question.getType(),
                        question.getQuestion(),
                        givenAnswerDisplay(response, question),
                        mentorMode ? correctAnswerDisplay(question) : null,
                        !hiddenFromEmployee && Boolean.TRUE.equals(response.getCorrect()),
                        question.getPoints(),
                        hiddenFromEmployee ? null : response.getAwardedPoints(),
                        hiddenFromEmployee ? "pending" : gradingStatus(response, question),
                        gradingNote(response, question, mentorMode),
                        ResponseReview.name(response.reviewStatusOrNone()),
                        ResponseReview.gradedByName(response.getGradedBy()),
                        showAiFeedback && !hiddenFromEmployee ? response.getAiFeedback() : null,
                        response.getMentorComment(),
                        mentorMode ? response.getAiConfidence() : null
                ));
            }

            String assessmentName = assessmentNameCache.computeIfAbsent(
                    assignment.getAssessmentId(),
                    id -> assessmentRepository.findById(id)
                            .map(assessment -> assessment.getTitle() == null || assessment.getTitle().isBlank() ? "Ассессмент #" + id : assessment.getTitle())
                            .orElse("Ассессмент #" + id)
            );
            String employeeName = personNameCache.computeIfAbsent(
                    attempt.getPersonId(),
                    id -> personRepository.findById(id)
                            .map(person -> {
                                String name = fullName(person);
                                return name.isBlank() ? "Сотрудник #" + id : name;
                            })
                            .orElse("Сотрудник #" + id)
            );

            attempts.add(new ResultAttemptAggregate(
                    attempt.getId(),
                    assignment.getAssessmentId(),
                    assessmentName,
                    attempt.getPersonId(),
                    employeeName,
                    attempt.getOrdinal(),
                    attempt.getCompletedAt(),
                    statsResponse(results),
                    results
            ));
        }

        attempts.sort((left, right) -> {
            if (left.completedAt() == null && right.completedAt() == null) {
                return Integer.compare(right.attemptId(), left.attemptId());
            }
            if (left.completedAt() == null) {
                return 1;
            }
            if (right.completedAt() == null) {
                return -1;
            }
            int completedAtCompare = right.completedAt().compareTo(left.completedAt());
            return completedAtCompare != 0
                    ? completedAtCompare
                    : Integer.compare(right.attemptId(), left.attemptId());
        });

        int total = attempts.stream().map(ResultAttemptAggregate::stats).mapToInt(ResultStatsResponse::total).sum();
        long right = attempts.stream().map(ResultAttemptAggregate::stats).mapToLong(ResultStatsResponse::right).sum();

        return new ResultDataResponse(
                statsResponse(total, right),
                assessmentId == null ? null : assessmentRepository.findById(assessmentId).map(Assessment::getTitle).orElse(null),
                teamId == null ? null : teamRepository.findById(teamId).map(Team::getName).orElse(null),
                employeeId == null ? null : personRepository.findById(employeeId).map(this::fullName).orElse(null),
                attempts.size(),
                attempts.stream()
                        .map(attempt -> new ResultAttemptResponse(
                                attempt.attemptId(),
                                attempt.assessmentId(),
                                attempt.assessmentName(),
                                attempt.employeeId(),
                                attempt.employeeName(),
                                attempt.attemptOrdinal(),
                                attempt.completedAt(),
                                attempt.stats(),
                                attempt.results()
                        ))
                        .toList()
        );
    }

    private ResultStatsResponse statsResponse(List<ResultItemResponse> results) {
        return statsResponse(results.size(), results.stream().filter(ResultItemResponse::correct).count());
    }

    private ResultStatsResponse statsResponse(int total, long right) {
        BigDecimal percent = total == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(right * 100.0 / total).setScale(2, RoundingMode.HALF_UP);
        return new ResultStatsResponse(total, right, percent);
    }

    private static boolean isReviewPending(QuestionResponse response) {
        int status = response.reviewStatusOrNone();
        return status == ResponseReview.AI_PENDING || status == ResponseReview.NEEDS_MENTOR;
    }

    private String gradingStatus(QuestionResponse response, Question question) {
        if (Boolean.TRUE.equals(response.getCorrect())) {
            return "correct";
        }
        if (isPartiallyCreditedTextAnswer(response, question)) {
            return "partial";
        }
        return "incorrect";
    }

    private String gradingNote(QuestionResponse response, Question question, boolean mentorMode) {
        if (response.getReviewStatus() == null) {
            // Ответы, сданные до появления статуса проверки.
            return mentorMode && requiresTextAnswerMentorReview(response, question) ? TEXT_ANSWER_REVIEW_NOTE : null;
        }
        return switch (response.getReviewStatus()) {
            case ResponseReview.AI_PENDING -> mentorMode ? "Ответ проверяется ИИ — баллы пока предварительные." : null;
            case ResponseReview.NEEDS_MENTOR -> mentorMode ? "Нужна проверка наставника." : null;
            case ResponseReview.AI_GRADED -> mentorMode ? "Оценено ИИ." : null;
            default -> null;
        };
    }

    private boolean requiresTextAnswerMentorReview(QuestionResponse response, Question question) {
        return QuestionTypeSupport.isText(question.getType())
                && Boolean.TRUE.equals(response.getCorrect())
                && !TextAnswerEvaluator.isExactAcceptedAnswer(question.getCorrectAnswer(), response.getAnswerText());
    }

    private boolean isPartiallyCreditedTextAnswer(QuestionResponse response, Question question) {
        return QuestionTypeSupport.isText(question.getType())
                && !Boolean.TRUE.equals(response.getCorrect())
                && response.getAwardedPoints() != null
                && response.getAwardedPoints().compareTo(BigDecimal.ZERO) > 0;
    }

    private Set<Integer> personIdsForFilter(Integer teamId, Integer employeeId, Integer mentorPersonId) {
        Set<Integer> personIds = mentorPersonId == null
                ? new LinkedHashSet<>()
                : personIdsForMentor(mentorPersonId);
        if (teamId != null) {
            Set<Integer> teamPersonIds = teamMembershipRepository.findByTeamIdAndRemovedAtUtcIsNull(teamId)
                    .stream()
                    .filter(membership -> membership.getRole() == TEAM_ROLE_EMPLOYEE)
                    .map(TeamMembership::getPersonId)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            if (mentorPersonId == null) {
                personIds.addAll(teamPersonIds);
            } else {
                personIds.retainAll(teamPersonIds);
            }
        }
        if (employeeId != null) {
            if (mentorPersonId == null || personIds.contains(employeeId)) {
                personIds.clear();
                personIds.add(employeeId);
            } else {
                personIds.clear();
            }
        }
        return personIds;
    }

    private Set<Integer> personIdsForCurrentEmployee(Integer employeePersonId) {
        if (employeePersonId == null) {
            return Set.of();
        }
        return Set.of(employeePersonId);
    }

    private Set<Integer> skillIdsForCurrentEmployee(Integer employeePersonId) {
        Set<Integer> skillIds = new LinkedHashSet<>();

        skillMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(employeePersonId)
                .stream()
                .map(SkillMembership::getSkillId)
                .forEach(skillIds::add);

        for (AssessmentAttempt attempt : assessmentAttemptRepository.findByPersonId(employeePersonId)) {
            if (attempt.getStatus() == 1) {
                continue;
            }
            AssessmentAssignment assignment = assessmentAssignmentRepository.findById(attempt.getAssessmentAssignmentId()).orElse(null);
            if (assignment == null) {
                continue;
            }
            skillIdsForAssignment(assignment).forEach(skillIds::add);
        }

        return skillIds;
    }

    private Set<Integer> assessmentIdsForCurrentEmployee(Integer skillId, Integer assessmentId) {
        if (skillId == null && assessmentId == null) {
            return Set.of();
        }
        Set<Integer> ids = skillId == null
                ? assessmentRepository.findAll().stream()
                    .map(Assessment::getId)
                    .collect(Collectors.toCollection(LinkedHashSet::new))
                : assessmentService.findAll(skillId).stream()
                    .map(Assessment::getId)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        if (assessmentId != null) {
            ids.retainAll(Set.of(assessmentId));
        }
        return ids;
    }

    private Set<Integer> skillIdsForAssignment(AssessmentAssignment assignment) {
        Set<Integer> skillIds = new LinkedHashSet<>();

        if (assignment.getCourseArticleId() != null) {
            articleRepository.findById(assignment.getCourseArticleId())
                    .map(Article::getSkillId)
                    .ifPresent(skillIds::add);
        }

        if (assignment.getCourseVersionId() != null) {
            courseVersionRepository.findById(assignment.getCourseVersionId())
                    .flatMap(version -> courseTemplateRepository.findById(version.getCourseTemplateId()))
                    .map(CourseTemplate::getSkillId)
                    .ifPresent(skillIds::add);
        }

        if (assignment.getMentoringAssignmentId() != null) {
            mentoringAssignmentRepository.findById(assignment.getMentoringAssignmentId())
                    .flatMap(mentoringAssignment -> skillMembershipRepository.findById(mentoringAssignment.getSkillMembershipId()))
                    .map(SkillMembership::getSkillId)
                    .ifPresent(skillIds::add);
        }

        return skillIds;
    }

    private Set<Integer> assessmentIdsForFilters(Integer skillId, Integer articleId, Integer assessmentId, Integer mentorPersonId) {
        Set<Integer> assessmentIds = mentorPersonId == null
                ? assessmentRepository.findAll().stream()
                    .map(Assessment::getId)
                    .collect(Collectors.toCollection(LinkedHashSet::new))
                : mentorAssessmentIds(mentorPersonId);
        if (skillId != null) {
            Set<Integer> skillAssessmentIds = assessmentService.findAll(skillId).stream()
                    .map(Assessment::getId)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            assessmentIds.retainAll(skillAssessmentIds);
        }
        if (articleId != null) {
            Set<Integer> articleAssessmentIds = new LinkedHashSet<>();
            Article article = articleRepository.findById(articleId).orElse(null);
            if (article != null
                    && (mentorPersonId == null || articleOwnedByMentor(article, mentorPersonId))) {
                articleAssessmentLinkService.findAssessmentIdsByArticleId(articleId)
                        .forEach(articleAssessmentIds::add);
                assessmentAssignmentRepository.findByCourseArticleId(articleId)
                        .stream()
                        .map(AssessmentAssignment::getAssessmentId)
                        .forEach(articleAssessmentIds::add);
                if (article.getLinkedAssessmentId() != null) {
                    articleAssessmentIds.add(article.getLinkedAssessmentId());
                }
            }
            assessmentIds.retainAll(articleAssessmentIds);
        }
        if (assessmentId != null) {
            assessmentIds.retainAll(Set.of(assessmentId));
        }
        return assessmentIds;
    }

    private void requireMentorResultFilters(Integer mentorPersonId,
                                             Integer skillId,
                                             Integer articleId,
                                             Integer assessmentId,
                                             Integer teamId,
                                             Integer employeeId) {
        Set<Integer> skillIds = mentorSkillIds(mentorPersonId);
        if (skillId != null && !skillIds.contains(skillId)) {
            throw new AccessDeniedException("Skill does not belong to current mentor.");
        }
        if (articleId != null) {
            Article article = articleRepository.findById(articleId)
                    .orElseThrow(() -> new org.santayn.skillcheck.service.ResourceNotFoundException(
                            "Course article not found: " + articleId
                    ));
            if (!articleOwnedByMentor(article, mentorPersonId)) {
                throw new AccessDeniedException("Article does not belong to current mentor.");
            }
        }
        if (assessmentId != null && !mentorAssessmentIds(mentorPersonId).contains(assessmentId)) {
            throw new AccessDeniedException("Assessment does not belong to current mentor.");
        }
        if (teamId != null && !mentorTeamIds(mentorPersonId).contains(teamId)) {
            throw new AccessDeniedException("Team does not belong to current mentor.");
        }
        if (employeeId != null && !personIdsForMentor(mentorPersonId).contains(employeeId)) {
            throw new AccessDeniedException("Employee is not taught by current mentor.");
        }
    }

    private Set<Integer> mentorSkillIds(Integer mentorPersonId) {
        return skillMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(mentorPersonId)
                .stream()
                .filter(membership -> membership.getRole() == SKILL_ROLE_MENTOR)
                .map(SkillMembership::getSkillId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<Integer> mentorTeamIds(Integer mentorPersonId) {
        Set<Integer> membershipIds = skillMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(mentorPersonId)
                .stream()
                .filter(membership -> membership.getRole() == SKILL_ROLE_MENTOR)
                .map(SkillMembership::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return mentoringAssignmentRepository.findAll().stream()
                .filter(assignment -> membershipIds.contains(assignment.getSkillMembershipId()))
                .map(MentoringAssignment::getTeamId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<Integer> personIdsForMentor(Integer mentorPersonId) {
        return mentorTeamIds(mentorPersonId).stream()
                .flatMap(teamId -> teamMembershipRepository.findByTeamIdAndRemovedAtUtcIsNull(teamId).stream())
                .filter(membership -> membership.getRole() == TEAM_ROLE_EMPLOYEE)
                .map(TeamMembership::getPersonId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<Integer> mentorAssessmentIds(Integer mentorPersonId) {
        return mentorAssessmentScopeService.mentorAssessmentIds(mentorPersonId);
    }

    private List<CourseTemplate> mentorTemplates(Integer skillId, Integer mentorPersonId) {
        return courseTemplateRepository.findByFilters(skillId, mentorPersonId, false);
    }

    private List<Article> mentorArticles(Integer skillId, Integer mentorPersonId) {
        LinkedHashMap<Integer, Article> articlesById = new LinkedHashMap<>();

        skillMembershipRepository.findByFilters(skillId, mentorPersonId, null, true)
                .stream()
                .filter(membership -> membership.getRole() == SKILL_ROLE_MENTOR)
                .forEach(membership -> articleRepository.findBySkillMembershipIdOrderByOrdinalAsc(membership.getId())
                        .forEach(article -> articlesById.put(article.getId(), article)));

        for (CourseTemplate template : mentorTemplates(skillId, mentorPersonId)) {
            for (CourseVersion version : courseVersionRepository.findByCourseTemplateIdOrderByVersionNumberDesc(template.getId())) {
                articleRepository.findByCourseVersionIdOrderByOrdinalAsc(version.getId())
                        .forEach(article -> articlesById.putIfAbsent(article.getId(), article));
            }
        }

        return articlesById.values()
                .stream()
                .sorted((left, right) ->
                        Integer.compare(resultArticleVersionNumber(right), resultArticleVersionNumber(left))
                                != 0
                                ? Integer.compare(resultArticleVersionNumber(right), resultArticleVersionNumber(left))
                                : (left.getOrdinal() != right.getOrdinal()
                                   ? Integer.compare(left.getOrdinal(), right.getOrdinal())
                                   : String.valueOf(left.getTitle()).compareToIgnoreCase(String.valueOf(right.getTitle())))
                )
                .toList();
    }

    private boolean articleOwnedByMentor(Article article, Integer mentorPersonId) {
        if (article.getSkillMembershipId() != null) {
            SkillMembership membership = skillMembershipRepository.findById(article.getSkillMembershipId()).orElse(null);
            return membership != null && Objects.equals(membership.getPersonId(), mentorPersonId);
        }
        CourseVersion version = courseVersionRepository.findById(article.getCourseVersionId()).orElse(null);
        if (version == null) {
            return false;
        }
        CourseTemplate template = courseTemplateRepository.findById(version.getCourseTemplateId()).orElse(null);
        return template != null && Objects.equals(template.getAuthorPersonId(), mentorPersonId);
    }

    private ResultArticleResponse resultArticleResponse(Article article, Integer skillId, String skillName) {
        if (article.getCourseVersionId() != null) {
            CourseVersion version = courseVersionRepository.findById(article.getCourseVersionId()).orElse(null);
            CourseTemplate template = version == null ? null : courseTemplateRepository.findById(version.getCourseTemplateId()).orElse(null);
            return new ResultArticleResponse(
                    article.getId(),
                    article.getCourseVersionId(),
                    skillId,
                    template != null ? template.getName() : skillName,
                    version != null ? version.getVersionNumber() : 0,
                    article.getOrdinal(),
                    article.getTitle()
            );
        }

        return new ResultArticleResponse(
                article.getId(),
                null,
                skillId,
                skillName,
                0,
                article.getOrdinal(),
                article.getTitle()
        );
    }

    private int resultArticleVersionNumber(Article article) {
        if (article.getCourseVersionId() == null) {
            return 0;
        }
        return courseVersionRepository.findById(article.getCourseVersionId())
                .map(CourseVersion::getVersionNumber)
                .orElse(0);
    }

    private Optional<ResultSkillResponse> skillResponse(SkillMembership membership) {
        return skillRepository.findById(membership.getSkillId())
                .map(skill -> new ResultSkillResponse(
                        skill.getId(),
                        skill.getName(),
                        skill.getDescription(),
                        membership.getId()
                ));
    }

    private ResultAssessmentResponse assessmentResponse(Assessment assessment) {
        return new ResultAssessmentResponse(assessment.getId(), assessment.getTitle(), assessment.getDescription(), assessment.getQuestionCount());
    }

    private String givenAnswerDisplay(QuestionResponse response, Question question) {
        if (QuestionTypeSupport.isMatching(question.getType())) {
            return QuestionTypeSupport.displaySubmittedMatchingPairs(question.getCorrectAnswer(), response.getAnswerText());
        }
        List<Long> selectedOptionIds = selectedOptionRepository.findByQuestionResponseId(response.getId())
                .stream()
                .map(SelectedOption::getQuestionOptionId)
                .toList();
        if (QuestionTypeSupport.usesSelectableOptions(question.getType()) && !selectedOptionIds.isEmpty()) {
            Map<Long, QuestionOption> options = questionOptionRepository.findAllById(selectedOptionIds)
                    .stream()
                    .collect(Collectors.toMap(QuestionOption::getId, option -> option, (left, right) -> left, LinkedHashMap::new));
            return selectedOptionIds.stream()
                    .map(options::get)
                    .filter(option -> option != null && question.getId().equals(option.getAssessmentQuestionId()))
                    .map(QuestionOption::getText)
                    .collect(Collectors.joining(", "));
        }
        return response.getAnswerText();
    }

    private String correctAnswerDisplay(Question question) {
        if (QuestionTypeSupport.isMatching(question.getType())) {
            return QuestionTypeSupport.displayMatchingPairs(question.getCorrectAnswer());
        }
        if (!QuestionTypeSupport.usesSelectableOptions(question.getType())) {
            return question.getCorrectAnswer();
        }
        List<QuestionOption> options = questionOptionRepository.findByAssessmentQuestionIdOrderByOrdinalAsc(question.getId())
                .stream()
                .filter(QuestionOption::isCorrect)
                .toList();
        if (!options.isEmpty()) {
            return options.stream().map(QuestionOption::getText).collect(Collectors.joining(", "));
        }
        return question.getCorrectAnswer();
    }

    private Integer currentPersonId(Authentication authentication) {
        return requireCurrentPersonId(currentUser(authentication));
    }

    private UserRegisterService.CurrentUser currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new BadCredentialsException("Authentication is required.");
        }
        return userRegisterService.currentUser(authentication.getName());
    }

    private Integer requireCurrentPersonId(UserRegisterService.CurrentUser user) {
        if (user.personId() == null) {
            throw new IllegalArgumentException("Current user is not bound to a person.");
        }
        return user.personId();
    }

    private boolean hasRole(UserRegisterService.CurrentUser user, String roleName) {
        if (user == null || user.roles() == null || roleName == null) {
            return false;
        }
        String normalizedRoleName = roleName.trim().toUpperCase(java.util.Locale.ROOT);
        return user.roles()
                .stream()
                .filter(role -> role != null && !role.isBlank())
                .map(role -> role.trim().toUpperCase(java.util.Locale.ROOT))
                .anyMatch(role -> role.equals(normalizedRoleName) || role.equals("ROLE_" + normalizedRoleName));
    }

    private String fullName(Person person) {
        return java.util.stream.Stream.of(person.getLastName(), person.getFirstName())
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" "));
    }

    public record ResultSkillResponse(Integer id, String name, String description, Integer membershipId) {
    }

    public record ResultArticleResponse(Integer id, Integer courseVersionId, Integer skillId, String courseName,
                                        int versionNumber, int ordinal, String title) {
    }

    public record ResultAssessmentResponse(Integer id, String title, String description, int questionCount) {
    }

    public record ResultTeamResponse(Integer id, String name, String code, Integer departmentId) {
    }

    public record ResultPersonResponse(Integer id, String firstName, String lastName, String fullName, String email) {
    }

    public record ResultDataResponse(ResultStatsResponse stats,
                                     String selectedAssessmentName,
                                     String selectedTeamName,
                                     String selectedEmployeeName,
                                     int attemptCount,
                                     List<ResultAttemptResponse> attempts) {
    }

    public record ResultStatsResponse(int total, long right, BigDecimal percent) {
    }

    public record ResultAttemptResponse(Integer attemptId,
                                        Integer assessmentId,
                                        String assessmentName,
                                        Integer employeeId,
                                        String employeeName,
                                        int attemptOrdinal,
                                        java.time.Instant completedAt,
                                        ResultStatsResponse stats,
                                        List<ResultItemResponse> results) {
    }

    public record ResultItemResponse(Long responseId,
                                     int questionType,
                                     String questionText,
                                     String givenAnswer,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) String correctAnswer,
                                     boolean correct,
                                     BigDecimal questionPoints,
                                     BigDecimal awardedPoints,
                                     String gradingStatus,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) String gradingNote,
                                     String reviewStatus,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) String gradedBy,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) String aiFeedback,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) String mentorComment,
                                     @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal aiConfidence) {
    }

    private record ResultAttemptAggregate(Integer attemptId,
                                          Integer assessmentId,
                                          String assessmentName,
                                          Integer employeeId,
                                          String employeeName,
                                          int attemptOrdinal,
                                          java.time.Instant completedAt,
                                          ResultStatsResponse stats,
                                          List<ResultItemResponse> results) {
    }
}
