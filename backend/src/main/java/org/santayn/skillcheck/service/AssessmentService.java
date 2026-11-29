package org.santayn.skillcheck.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionOption;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.question.ResponseReview;
import org.santayn.skillcheck.models.question.SelectedOption;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.models.assessment.AssessmentQuestionSelectionRule;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.ArticleAssessmentLinkRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.SelectedOptionRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentQuestionSelectionRuleRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.santayn.skillcheck.service.ai.TextAnswerGradingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssessmentService {


    private final AssessmentRepository assessmentRepository;
    private final AssessmentAssignmentRepository assessmentAssignmentRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final QuestionResponseRepository questionResponseRepository;
    private final SelectedOptionRepository selectedOptionRepository;
    private final PersonRepository personRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final MentoringAssignmentRepository mentoringAssignmentRepository;
    private final MentoringAssignmentEnrollmentRepository mentoringAssignmentEnrollmentRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final ArticleRepository articleRepository;
    private final ArticleAssessmentLinkRepository articleAssessmentLinkRepository;
    private final AssessmentQuestionSelectionRuleRepository selectionRuleRepository;
    private final TopicRepository topicRepository;
    private final TextAnswerGradingService textAnswerGradingService;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<Assessment> findAll() {
        return sortAssessments(assessmentRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<Assessment> findAll(Integer skillId) {
        return skillId == null
                ? findAll()
                : sortAssessments(assessmentRepository.findBySkillId(skillId));
    }

    @Transactional(readOnly = true)
    public Assessment get(Integer id) {
        return assessmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + id));
    }

    @Transactional(readOnly = true)
    public boolean belongsToSkill(Integer assessmentId, Integer skillId) {
        if (skillId == null) {
            return assessmentRepository.existsById(assessmentId);
        }
        return assessmentRepository.existsInSkill(assessmentId, skillId);
    }

    @Transactional
    public Assessment create(String title, String description, LocalTime duration, int attemptsAllowed, int questionCount) {
        return create(title, description, duration, attemptsAllowed, questionCount, List.of(), null);
    }

    @Transactional
    public Assessment create(String title,
                       String description,
                       LocalTime duration,
                       int attemptsAllowed,
                       int questionCount,
                       List<SelectionRuleInput> selectionRules) {
        return create(title, description, duration, attemptsAllowed, questionCount, selectionRules, null);
    }

    @Transactional
    public Assessment create(String title,
                       String description,
                       LocalTime duration,
                       int attemptsAllowed,
                       int questionCount,
                       List<SelectionRuleInput> selectionRules,
                       Integer authorPersonId) {
        Assessment assessment = new Assessment();
        assessment.setTitle(DepartmentService.requireText(title, "Title"));
        assessment.setDescription(DepartmentService.trimToNull(description));
        assessment.setDuration(duration);
        assessment.setAttemptsAllowed(Math.max(1, attemptsAllowed));
        assessment.setQuestionCount(Math.max(1, questionCount));
        assessment.setAuthorPersonId(authorPersonId);
        assessment = assessmentRepository.save(assessment);
        replaceSelectionRules(assessment, selectionRules);
        return assessment;
    }

    @Transactional
    public Assessment update(Integer assessmentId, String title, String description, LocalTime duration, int attemptsAllowed, int questionCount) {
        Assessment assessment = get(assessmentId);
        assessment.setTitle(DepartmentService.requireText(title, "Title"));
        assessment.setDescription(DepartmentService.trimToNull(description));
        assessment.setDuration(duration);
        assessment.setAttemptsAllowed(Math.max(1, attemptsAllowed));
        int normalizedQuestionCount = Math.max(1, questionCount);
        List<AssessmentQuestionSelectionRule> rules =
                selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assessmentId);
        if (!rules.isEmpty()) {
            int rulesQuestionCount = rules.stream()
                    .mapToInt(AssessmentQuestionSelectionRule::getQuestionCount)
                    .sum();
            if (normalizedQuestionCount != rulesQuestionCount) {
                throw new IllegalArgumentException(
                        "QuestionCount must equal the total count from selection rules: "
                                + rulesQuestionCount
                );
            }
        }
        assessment.setQuestionCount(normalizedQuestionCount);
        return assessment;
    }

    @Transactional
    public Assessment updateShowAiFeedback(Integer assessmentId, boolean showAiFeedback) {
        Assessment assessment = get(assessmentId);
        assessment.setShowAiFeedback(showAiFeedback);
        return assessment;
    }

    @Transactional
    public void delete(Integer assessmentId) {
        Assessment assessment = get(assessmentId);

        List<AssessmentAssignment> assignments = assessmentAssignmentRepository.findByAssessmentId(assessmentId);
        List<Integer> assignmentIds = assignments.stream()
                .map(AssessmentAssignment::getId)
                .toList();
        if (!assignmentIds.isEmpty()) {
            List<AssessmentAttempt> attempts = assessmentAttemptRepository.findByAssessmentAssignmentIdIn(assignmentIds);
            List<Integer> attemptIds = attempts.stream()
                    .map(AssessmentAttempt::getId)
                    .toList();
            if (!attemptIds.isEmpty()) {
                List<QuestionResponse> responses = questionResponseRepository.findByAssessmentAttemptIdIn(attemptIds);
                List<Long> responseIds = responses.stream()
                        .map(QuestionResponse::getId)
                        .toList();
                if (!responseIds.isEmpty()) {
                    selectedOptionRepository.deleteByQuestionResponseIdIn(responseIds);
                    questionResponseRepository.deleteAllInBatch(responses);
                }
                assessmentAttemptRepository.deleteAllInBatch(attempts);
            }
            assessmentAssignmentRepository.deleteAllInBatch(assignments);
            // Пакетные удаления не трогают загруженные объекты: попытки и ответы остались бы в контексте
            // со ссылками на удаляемые назначения и вопросы, и flush падал бы с TransientObjectException.
            entityManager.flush();
            entityManager.clear();
        }

        List<Question> directQuestions = questionRepository.findByAssessmentIdOrderByOrdinalAsc(assessmentId);
        List<Long> directQuestionIds = directQuestions.stream()
                .map(Question::getId)
                .toList();
        if (!directQuestionIds.isEmpty()) {
            questionOptionRepository.deleteByAssessmentQuestionIdIn(directQuestionIds);
            questionRepository.deleteByAssessmentId(assessmentId);
        }

        articleRepository.findByLinkedAssessmentId(assessmentId)
                .forEach(article -> article.setLinkedAssessmentId(null));
        articleAssessmentLinkRepository.deleteByAssessmentId(assessmentId);
        selectionRuleRepository.deleteByAssessmentId(assessmentId);
        assessmentRepository.delete(assessment);
    }

    @Transactional(readOnly = true)
    public List<AssessmentQuestionSelectionRule> findSelectionRules(Integer assessmentId) {
        if (!assessmentRepository.existsById(assessmentId)) {
            throw new IllegalArgumentException("Assessment not found: " + assessmentId);
        }
        return selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assessmentId);
    }

    @Transactional
    public List<AssessmentQuestionSelectionRule> replaceSelectionRules(Integer assessmentId, List<SelectionRuleInput> selectionRules) {
        Assessment assessment = get(assessmentId);
        List<AssessmentQuestionSelectionRule> rules = replaceSelectionRules(assessment, selectionRules);
        if (rules.isEmpty()) {
            int activeDirectQuestions = questionRepository
                    .findByAssessmentIdAndActiveTrueOrderByOrdinalAsc(assessmentId)
                    .size();
            assessment.setQuestionCount(Math.max(1, activeDirectQuestions));
        }
        return rules;
    }

    @Transactional(readOnly = true)
    public List<AssessmentAssignment> findAssignments(Integer assessmentId,
                                                Integer courseVersionId,
                                                Integer courseArticleId,
                                                Integer mentoringAssignmentId) {
        requireAtMostOneFilter("assessment assignment", assessmentId, courseVersionId, courseArticleId, mentoringAssignmentId);
        if (assessmentId != null) {
            return assessmentAssignmentRepository.findByAssessmentId(assessmentId);
        }
        if (courseVersionId != null) {
            return assessmentAssignmentRepository.findByCourseVersionId(courseVersionId);
        }
        if (courseArticleId != null) {
            return assessmentAssignmentRepository.findByCourseArticleId(courseArticleId);
        }
        if (mentoringAssignmentId != null) {
            return assessmentAssignmentRepository.findByMentoringAssignmentId(mentoringAssignmentId);
        }
        return assessmentAssignmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public AssessmentAssignment getAssignment(Integer id) {
        return assessmentAssignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment assignment not found: " + id));
    }

    @Transactional
    public AssessmentAssignment assign(Integer assessmentId,
                                 int scope,
                                 Integer courseVersionId,
                                 Integer courseArticleId,
                                 Integer mentoringAssignmentId,
                                 Instant availableFromUtc,
                                 Instant availableUntilUtc,
                                 int status) {
        if (!assessmentRepository.existsById(assessmentId)) {
            throw new IllegalArgumentException("Assessment not found: " + assessmentId);
        }
        requireAssignmentScope(scope, courseVersionId, courseArticleId, mentoringAssignmentId);
        requireAssignmentTimeRange(availableFromUtc, availableUntilUtc);
        requireAssignmentUnique(assessmentId, scope, courseVersionId, courseArticleId, mentoringAssignmentId);

        AssessmentAssignment assignment = new AssessmentAssignment();
        assignment.setAssessmentId(assessmentId);
        assignment.setScope(scope);
        assignment.setCourseVersionId(courseVersionId);
        assignment.setCourseArticleId(courseArticleId);
        assignment.setMentoringAssignmentId(mentoringAssignmentId);
        assignment.setAvailableFromUtc(availableFromUtc);
        assignment.setAvailableUntilUtc(availableUntilUtc);
        assignment.setStatus(normalizeStatus(status, 1, 4, 1));
        return assessmentAssignmentRepository.save(assignment);
    }

    @Transactional
    public AssessmentAssignment updateAssignment(Integer assignmentId,
                                           int scope,
                                           Integer courseVersionId,
                                           Integer courseArticleId,
                                           Integer mentoringAssignmentId,
                                           Instant availableFromUtc,
                                           Instant availableUntilUtc,
                                           int status) {
        AssessmentAssignment assignment = getAssignment(assignmentId);
        requireAssignmentScope(scope, courseVersionId, courseArticleId, mentoringAssignmentId);
        requireAssignmentTimeRange(availableFromUtc, availableUntilUtc);
        requireAssignmentUnique(assignment.getAssessmentId(), scope, courseVersionId, courseArticleId, mentoringAssignmentId, assignmentId);

        assignment.setScope(scope);
        assignment.setCourseVersionId(courseVersionId);
        assignment.setCourseArticleId(courseArticleId);
        assignment.setMentoringAssignmentId(mentoringAssignmentId);
        assignment.setAvailableFromUtc(availableFromUtc);
        assignment.setAvailableUntilUtc(availableUntilUtc);
        assignment.setStatus(normalizeStatus(status, 1, 4, 1));
        return assignment;
    }

    @Transactional
    public AssessmentAssignment updateAssignmentStatus(Integer assignmentId, int status) {
        AssessmentAssignment assignment = getAssignment(assignmentId);
        assignment.setStatus(normalizeStatus(status, 1, 4, 1));
        return assignment;
    }

    @Transactional(readOnly = true)
    public List<AssessmentAttempt> findAttempts(Integer assessmentAssignmentId, Integer personId) {
        if (assessmentAssignmentId != null && personId != null) {
            return assessmentAttemptRepository.findByAssessmentAssignmentIdAndPersonId(assessmentAssignmentId, personId);
        }
        if (assessmentAssignmentId != null) {
            return assessmentAttemptRepository.findByAssessmentAssignmentId(assessmentAssignmentId);
        }
        if (personId != null) {
            return assessmentAttemptRepository.findByPersonId(personId);
        }
        return assessmentAttemptRepository.findAll();
    }

    @Transactional(readOnly = true)
    public AssessmentAttempt getAttempt(Integer id) {
        return assessmentAttemptRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment attempt not found: " + id));
    }

    @Transactional(readOnly = true)
    public int attemptsRemaining(Integer assessmentAssignmentId, Integer personId) {
        AssessmentAssignment assignment = getAssignment(assessmentAssignmentId);
        Assessment assessment = get(assignment.getAssessmentId());
        long used = assessmentAttemptRepository.countByAssessmentIdAndPersonId(assessment.getId(), personId);
        return Math.max(0, assessment.getAttemptsAllowed() - (int) used);
    }

    @Transactional(readOnly = true)
    public boolean hasInProgressAttempt(Integer assessmentAssignmentId, Integer personId) {
        AssessmentAssignment assignment = getAssignment(assessmentAssignmentId);
        return assessmentAttemptRepository.findByAssessmentIdAndPersonId(assignment.getAssessmentId(), personId)
                .stream()
                .anyMatch(attempt -> attempt.getStatus() == 1);
    }

    @Transactional
    public AssessmentAttempt startAttempt(Integer assessmentAssignmentId, Integer personId, Integer mentoringAssignmentEnrollmentId) {
        AssessmentAssignment assignment = assessmentAssignmentRepository.findByIdForUpdate(assessmentAssignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment assignment not found: " + assessmentAssignmentId));
        Assessment assessment = assessmentRepository.findByIdForUpdate(assignment.getAssessmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assignment.getAssessmentId()));
        if (!personRepository.existsById(personId)) {
            throw new IllegalArgumentException("Person not found: " + personId);
        }
        MentoringAssignmentEnrollment enrollment = null;
        if (mentoringAssignmentEnrollmentId != null) {
            enrollment = mentoringAssignmentEnrollmentRepository.findById(mentoringAssignmentEnrollmentId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Mentoring assignment enrollment not found: " + mentoringAssignmentEnrollmentId
                    ));
            requireEnrollmentBelongsToPerson(enrollment, personId);
            requireEnrollmentMatchesAssignment(enrollment, assignment);
        }
        requireAssignmentAvailable(assignment);
        return createAttemptWhileAssessmentLocked(assignment, assessment, personId, enrollment);
    }

    @Transactional
    public AssessmentAttemptQuestionSet startOrResumeAttemptWithRandomQuestions(Integer assessmentAssignmentId,
                                                                          Integer personId,
                                                                          Integer mentoringAssignmentEnrollmentId) {
        AssessmentAssignment assignment = assessmentAssignmentRepository.findByIdForUpdate(assessmentAssignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment assignment not found: " + assessmentAssignmentId));
        Assessment assessment = assessmentRepository.findByIdForUpdate(assignment.getAssessmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assignment.getAssessmentId()));
        if (!personRepository.existsById(personId)) {
            throw new IllegalArgumentException("Person not found: " + personId);
        }
        MentoringAssignmentEnrollment enrollment = null;
        if (mentoringAssignmentEnrollmentId != null) {
            enrollment = mentoringAssignmentEnrollmentRepository.findById(mentoringAssignmentEnrollmentId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Mentoring assignment enrollment not found: " + mentoringAssignmentEnrollmentId
                    ));
            requireEnrollmentBelongsToPerson(enrollment, personId);
            requireEnrollmentMatchesAssignment(enrollment, assignment);
        }
        requireAssignmentAvailable(assignment);

        AssessmentAttempt existingAttempt = assessmentAttemptRepository.findByAssessmentIdAndPersonId(assessment.getId(), personId)
                .stream()
                .filter(attempt -> attempt.getStatus() == 1)
                .min(Comparator.comparing(AssessmentAttempt::getStartedAt))
                .orElse(null);
        if (existingAttempt != null) {
            List<Question> existingQuestions = questionsForAttempt(existingAttempt.getId());
            if (!existingQuestions.isEmpty()) {
                return new AssessmentAttemptQuestionSet(existingAttempt, existingQuestions);
            }
            List<Question> selectedQuestions = randomQuestionsForAssessment(assignment.getAssessmentId());
            createEmptyResponses(existingAttempt.getId(), selectedQuestions);
            return new AssessmentAttemptQuestionSet(existingAttempt, selectedQuestions);
        }

        AssessmentAttempt attempt = createAttemptWhileAssessmentLocked(assignment, assessment, personId, enrollment);
        List<Question> selectedQuestions = randomQuestionsForAssessment(assignment.getAssessmentId());
        createEmptyResponses(attempt.getId(), selectedQuestions);
        return new AssessmentAttemptQuestionSet(attempt, selectedQuestions);
    }

    private AssessmentAttempt createAttemptWhileAssessmentLocked(AssessmentAssignment assignment,
                                                     Assessment assessment,
                                                     Integer personId,
                                                     MentoringAssignmentEnrollment enrollment) {
        List<AssessmentAttempt> attempts = assessmentAttemptRepository.findByAssessmentIdAndPersonId(assessment.getId(), personId);
        if (attempts.stream().anyMatch(attempt -> attempt.getStatus() == 1)) {
            throw new AuthConflictException("An in-progress attempt already exists for assessment: " + assessment.getId());
        }
        if (attempts.size() >= assessment.getAttemptsAllowed()) {
            throw new IllegalArgumentException("Attempt limit exceeded for assessment: " + assessment.getId());
        }

        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setAssessmentAssignmentId(assignment.getId());
        attempt.setPersonId(personId);
        attempt.setMentoringAssignmentEnrollmentId(enrollment == null ? null : enrollment.getId());
        attempt.setOrdinal(attempts.size() + 1);
        attempt.setStatus(1);
        attempt.setStartedAt(Instant.now());
        return assessmentAttemptRepository.save(attempt);
    }

    @Transactional(readOnly = true)
    public List<Question> randomQuestionsForAssessment(Integer assessmentId) {
        return selectRandomQuestionsForAssessment(assessmentId);
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> findResponses(Integer assessmentAttemptId) {
        return questionResponseRepository.findByAssessmentAttemptIdOrderByIdAsc(assessmentAttemptId);
    }

    @Transactional(readOnly = true)
    public List<SelectedOption> findSelectedOptions(Long questionResponseId) {
        return selectedOptionRepository.findByQuestionResponseId(questionResponseId);
    }

    @Transactional
    public QuestionResponse submitResponse(Integer assessmentAttemptId,
                                           Long assessmentQuestionId,
                                           String answerText,
                                           List<Long> selectedOptionIds) {
        AssessmentAttempt attempt = getAttempt(assessmentAttemptId);
        if (attempt.getStatus() != 1) {
            throw new IllegalArgumentException("Assessment attempt is not in progress: " + assessmentAttemptId);
        }
        AssessmentAssignment assignment = assessmentAssignmentRepository.findById(attempt.getAssessmentAssignmentId())
                .orElseThrow(() -> new IllegalArgumentException("Assessment assignment not found: " + attempt.getAssessmentAssignmentId()));
        Question question = questionRepository.findById(assessmentQuestionId)
                .orElseThrow(() -> new IllegalArgumentException("Assessment question not found: " + assessmentQuestionId));

        QuestionResponse response = questionResponseRepository
                .findByAssessmentAttemptIdAndAssessmentQuestionId(assessmentAttemptId, assessmentQuestionId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Question was not selected for this attempt: " + assessmentQuestionId
                ));
        if (!questionBelongsToAssignmentAssessment(question, assignment)) {
            throw new IllegalArgumentException("Question does not belong to attempt assessment.");
        }
        response.setAnswerText(DepartmentService.trimToNull(answerText));
        applyAutomaticScore(response, question, selectedOptionIds);
        response = questionResponseRepository.save(response);
        replaceSelectedOptions(response.getId(), question, selectedOptionIds);
        textAnswerGradingService.scheduleAiReviewIfNeeded(response);
        return response;
    }

    @Transactional
    public AssessmentAttempt completeAttempt(Integer assessmentAttemptId) {
        AssessmentAttempt attempt = getAttempt(assessmentAttemptId);
        if (attempt.getStatus() != 1) {
            throw new IllegalArgumentException("Assessment attempt is not in progress: " + assessmentAttemptId);
        }
        attempt.setStatus(2);
        attempt.setCompletedAt(Instant.now());
        attempt.setScore(calculateScore(assessmentAttemptId));
        return attempt;
    }

    private void applyAutomaticScore(QuestionResponse response,
                                     Question question,
                                     List<Long> selectedOptionIds) {
        if (QuestionTypeSupport.isText(question.getType())) {
            textAnswerGradingService.gradeOnSubmit(response, question);
            return;
        }
        response.setGradedBy(ResponseReview.GRADED_BY_AUTO);
        response.setReviewStatus(ResponseReview.NONE);
        response.setGradedAtUtc(Instant.now());
        if (QuestionTypeSupport.usesSelectableOptions(question.getType())) {
            List<QuestionOption> questionOptions = questionOptionRepository.findByAssessmentQuestionIdOrderByOrdinalAsc(question.getId());
            if (questionOptions.isEmpty()) {
                response.setCorrect(false);
                response.setAwardedPoints(BigDecimal.ZERO);
                return;
            }

            Set<Long> selectedIds = new HashSet<>(selectedOptionIds == null ? List.of() : selectedOptionIds);
            Set<Long> correctIds = questionOptions
                    .stream()
                    .filter(QuestionOption::isCorrect)
                    .map(QuestionOption::getId)
                    .collect(Collectors.toSet());
            boolean automaticallyCorrect = !correctIds.isEmpty() && selectedIds.equals(correctIds);
            response.setCorrect(automaticallyCorrect);
            response.setAwardedPoints(automaticallyCorrect ? question.getPoints() : BigDecimal.ZERO);
            return;
        }

        if (QuestionTypeSupport.isMatching(question.getType())) {
            boolean automaticallyCorrect = isMatchingAnswerCorrect(question.getCorrectAnswer(), response.getAnswerText());
            response.setCorrect(automaticallyCorrect);
            response.setAwardedPoints(automaticallyCorrect ? question.getPoints() : BigDecimal.ZERO);
            return;
        }

        response.setCorrect(false);
        response.setAwardedPoints(BigDecimal.ZERO);
    }

    private void replaceSelectedOptions(Long questionResponseId, Question question, List<Long> selectedOptionIds) {
        if (selectedOptionIds == null) {
            return;
        }

        List<SelectedOption> existing = selectedOptionRepository.findByQuestionResponseId(questionResponseId);
        selectedOptionRepository.deleteAll(existing);
        selectedOptionRepository.flush();

        Set<Long> selectedIds = new HashSet<>(selectedOptionIds);
        if (selectedIds.isEmpty()) {
            return;
        }

        List<QuestionOption> options = questionOptionRepository.findAllById(selectedIds);
        if (options.size() != selectedIds.size()) {
            throw new IllegalArgumentException("One or more question options were not found.");
        }
        for (QuestionOption option : options) {
            if (!question.getId().equals(option.getAssessmentQuestionId())) {
                throw new IllegalArgumentException("Question option does not belong to the response question.");
            }
            SelectedOption selectedOption = new SelectedOption();
            selectedOption.setQuestionResponseId(questionResponseId);
            selectedOption.setQuestionOptionId(option.getId());
            selectedOptionRepository.save(selectedOption);
        }
    }

    private boolean isMatchingAnswerCorrect(String expectedRaw, String actualRaw) {
        List<QuestionTypeSupport.MatchingPair> expectedPairs = QuestionTypeSupport.parseMatchingPairs(expectedRaw);
        List<QuestionTypeSupport.MatchingPair> actualPairs = QuestionTypeSupport.parseMatchingPairs(actualRaw);
        if (expectedPairs.isEmpty() || actualPairs.isEmpty()) {
            return false;
        }

        Map<Integer, String> expectedByOrdinal = new LinkedHashMap<>();
        for (QuestionTypeSupport.MatchingPair pair : expectedPairs) {
            String normalizedRight = QuestionTypeSupport.normalizeComparable(pair.right());
            if (pair.ordinal() <= 0 || normalizedRight == null) {
                return false;
            }
            expectedByOrdinal.put(pair.ordinal(), normalizedRight);
        }

        Map<Integer, String> actualByOrdinal = new LinkedHashMap<>();
        for (QuestionTypeSupport.MatchingPair pair : actualPairs) {
            if (pair.ordinal() <= 0) {
                continue;
            }
            actualByOrdinal.put(pair.ordinal(), QuestionTypeSupport.normalizeComparable(pair.right()));
        }

        if (!actualByOrdinal.keySet().containsAll(expectedByOrdinal.keySet())) {
            return false;
        }

        for (Map.Entry<Integer, String> entry : expectedByOrdinal.entrySet()) {
            String actualValue = actualByOrdinal.get(entry.getKey());
            if (!Objects.equals(entry.getValue(), actualValue)) {
                return false;
            }
        }
        return true;
    }

    private BigDecimal calculateScore(Integer assessmentAttemptId) {
        return questionResponseRepository.findByAssessmentAttemptId(assessmentAttemptId)
                .stream()
                .map(QuestionResponse::getAwardedPoints)
                .filter(points -> points != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Question> selectRandomQuestionsForAssessment(Integer assessmentId) {
        Assessment assessment = get(assessmentId);
        List<AssessmentQuestionSelectionRule> rules = selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assessmentId);
        if (!rules.isEmpty()) {
            List<Question> selectedQuestions = new ArrayList<>();
            Set<Long> selectedQuestionIds = new HashSet<>();
            for (AssessmentQuestionSelectionRule rule : rules) {
                List<Question> selectedForRule = randomQuestionsForRule(rule, selectedQuestionIds);
                selectedQuestions.addAll(selectedForRule);
                selectedForRule.stream().map(Question::getId).forEach(selectedQuestionIds::add);
            }
            if (selectedQuestions.isEmpty()) {
                throw new IllegalArgumentException("Assessment has no active questions for configured topics: " + assessmentId);
            }
            Collections.shuffle(selectedQuestions);
            return List.copyOf(selectedQuestions);
        }

        List<Question> questions = new ArrayList<>(questionRepository.findByAssessmentIdAndActiveTrueOrderByOrdinalAsc(assessmentId));
        if (questions.isEmpty()) {
            throw new IllegalArgumentException("Assessment has no active questions: " + assessmentId);
        }

        Collections.shuffle(questions);
        int limit = Math.min(assessment.getQuestionCount(), questions.size());
        return List.copyOf(questions.subList(0, limit));
    }

    private List<Question> randomQuestionsForRule(AssessmentQuestionSelectionRule rule, Set<Long> alreadySelectedQuestionIds) {
        List<Question> selected = new ArrayList<>();
        selectRequiredQuestionType(rule, QuestionTypeSupport.TYPE_SINGLE, rule.getSingleAnswerQuestionCount(), selected, alreadySelectedQuestionIds);
        selectRequiredQuestionType(rule, QuestionTypeSupport.TYPE_MULTIPLE, rule.getMultipleAnswerQuestionCount(), selected, alreadySelectedQuestionIds);
        selectRequiredQuestionType(rule, QuestionTypeSupport.TYPE_MATCHING, rule.getMatchingQuestionCount(), selected, alreadySelectedQuestionIds);
        selectRequiredQuestionType(rule, QuestionTypeSupport.TYPE_TEXT, rule.getTextQuestionCount(), selected, alreadySelectedQuestionIds);

        int remaining = rule.getQuestionCount() - selected.size();
        if (remaining > 0) {
            List<Question> candidates = questionsForRule(rule)
                    .stream()
                    .filter(question -> !alreadySelectedQuestionIds.contains(question.getId()))
                    .filter(question -> selected.stream().noneMatch(selectedQuestion -> selectedQuestion.getId().equals(question.getId())))
                    .collect(Collectors.toCollection(ArrayList::new));
            Collections.shuffle(candidates);
            requireEnoughQuestions(rule, "any", candidates.size(), remaining);
            selected.addAll(candidates.subList(0, remaining));
        }

        return selected;
    }

    private void selectRequiredQuestionType(AssessmentQuestionSelectionRule rule,
                                            int questionType,
                                            int count,
                                            List<Question> selected,
                                            Set<Long> alreadySelectedQuestionIds) {
        if (count <= 0) {
            return;
        }

        List<Question> candidates = questionsForRule(rule, questionType)
                .stream()
                .filter(question -> !alreadySelectedQuestionIds.contains(question.getId()))
                .filter(question -> selected.stream().noneMatch(selectedQuestion -> selectedQuestion.getId().equals(question.getId())))
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(candidates);
        requireEnoughQuestions(rule, "type " + questionType, candidates.size(), count);
        selected.addAll(candidates.subList(0, count));
    }

    private static void requireEnoughQuestions(AssessmentQuestionSelectionRule rule, String bucket, int available, int required) {
        if (available < required) {
            String target = rule.getTopicId() == null
                    ? "article " + rule.getCourseArticleId()
                    : "topic " + rule.getTopicId();
            throw new IllegalArgumentException(
                    "Not enough active questions for assessment " + rule.getAssessmentId()
                            + ", " + target
                            + ", " + bucket
                            + ": required " + required
                            + ", available " + available
            );
        }
    }

    private List<Question> questionsForAttempt(Integer assessmentAttemptId) {
        return questionResponseRepository.findByAssessmentAttemptIdOrderByIdAsc(assessmentAttemptId)
                .stream()
                .map(response -> questionRepository.findById(response.getAssessmentQuestionId()).orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    private void createEmptyResponses(Integer attemptId, List<Question> questions) {
        for (Question question : questions) {
            QuestionResponse response = new QuestionResponse();
            response.setAssessmentAttemptId(attemptId);
            response.setAssessmentQuestionId(question.getId());
            questionResponseRepository.save(response);
        }
    }

    private List<AssessmentQuestionSelectionRule> replaceSelectionRules(Assessment assessment, List<SelectionRuleInput> selectionRules) {
        List<AssessmentQuestionSelectionRule> existingRules = selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assessment.getId());
        if (!existingRules.isEmpty()) {
            selectionRuleRepository.deleteAll(existingRules);
            selectionRuleRepository.flush();
        }

        if (selectionRules == null || selectionRules.isEmpty()) {
            return List.of();
        }

        Set<String> uniqueTargets = new HashSet<>();
        List<AssessmentQuestionSelectionRule> savedRules = new ArrayList<>();
        int ordinal = 1;
        int totalQuestionCount = 0;

        for (SelectionRuleInput input : selectionRules) {
            if (input == null) {
                throw new IllegalArgumentException("Selection rule must not be null.");
            }
            SelectionRuleContext context = resolveSelectionRuleContext(input.courseArticleId(), input.topicId());
            String targetKey = context.topicId() == null
                    ? "article:" + context.courseArticleId()
                    : "topic:" + context.topicId();
            if (!uniqueTargets.add(targetKey)) {
                throw new AuthConflictException("Duplicate question topic in assessment selection rules: " + targetKey);
            }
            requireSelectionRuleCounts(input);
            requireSelectionRulePoolAvailability(assessment.getId(), context, input);

            AssessmentQuestionSelectionRule rule = new AssessmentQuestionSelectionRule();
            rule.setAssessmentId(assessment.getId());
            rule.setCourseArticleId(context.courseArticleId());
            rule.setTopicId(context.topicId());
            rule.setQuestionCount(input.questionCount());
            rule.setTextQuestionCount(input.textQuestionCount());
            rule.setSingleAnswerQuestionCount(input.singleAnswerQuestionCount());
            rule.setMultipleAnswerQuestionCount(input.multipleAnswerQuestionCount());
            rule.setMatchingQuestionCount(input.matchingQuestionCount());
            rule.setOrdinal(input.ordinal() <= 0 ? ordinal : input.ordinal());
            savedRules.add(selectionRuleRepository.save(rule));
            totalQuestionCount += input.questionCount();
            ordinal++;
        }

        assessment.setQuestionCount(Math.max(1, totalQuestionCount));
        return savedRules;
    }

    private SelectionRuleContext resolveSelectionRuleContext(Integer courseArticleId, Integer topicId) {
        if (topicId == null) {
            if (courseArticleId == null || !articleRepository.existsById(courseArticleId)) {
                throw new IllegalArgumentException("Course article not found: " + courseArticleId);
            }
            return new SelectionRuleContext(courseArticleId, null);
        }

        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new IllegalArgumentException("Topic not found: " + topicId));
        Integer resolvedArticleId = topic.getCourseArticleId();
        if (courseArticleId != null && !articleRepository.existsById(courseArticleId)) {
            throw new IllegalArgumentException("Course article not found: " + courseArticleId);
        }
        if (courseArticleId != null && resolvedArticleId != null && !resolvedArticleId.equals(courseArticleId)) {
            throw new IllegalArgumentException("Topic " + topicId + " does not belong to article " + courseArticleId + ".");
        }
        return new SelectionRuleContext(courseArticleId != null ? courseArticleId : resolvedArticleId, topic.getId());
    }

    private static void requireSelectionRuleCounts(SelectionRuleInput input) {
        if (input.questionCount() < 1) {
            throw new IllegalArgumentException("QuestionCount must be positive.");
        }
        if (input.textQuestionCount() < 0
                || input.singleAnswerQuestionCount() < 0
                || input.multipleAnswerQuestionCount() < 0
                || input.matchingQuestionCount() < 0) {
            throw new IllegalArgumentException("Question type counts must be non-negative.");
        }
        int requiredByType = input.textQuestionCount()
                + input.singleAnswerQuestionCount()
                + input.multipleAnswerQuestionCount()
                + input.matchingQuestionCount();
        if (requiredByType > input.questionCount()) {
            throw new IllegalArgumentException("Question type counts must not exceed total topic question count.");
        }
    }

    private void requireSelectionRulePoolAvailability(Integer assessmentId,
                                                      SelectionRuleContext context,
                                                      SelectionRuleInput input) {
        if (context.topicId() == null) {
            requireEnoughQuestions(
                    articleRuleTarget(assessmentId, context),
                    "any",
                    questionRepository.findByAssessmentIdAndCourseArticleIdAndActiveTrueOrderByOrdinalAsc(
                            assessmentId,
                            context.courseArticleId()
                    ).size(),
                    input.questionCount()
            );
            requireEnoughQuestions(
                    articleRuleTarget(assessmentId, context),
                    QuestionTypeSupport.label(QuestionTypeSupport.TYPE_SINGLE),
                    questionRepository.findByAssessmentIdAndCourseArticleIdAndTypeAndActiveTrueOrderByOrdinalAsc(
                            assessmentId,
                            context.courseArticleId(),
                            QuestionTypeSupport.TYPE_SINGLE
                    ).size(),
                    input.singleAnswerQuestionCount()
            );
            requireEnoughQuestions(
                    articleRuleTarget(assessmentId, context),
                    QuestionTypeSupport.label(QuestionTypeSupport.TYPE_MULTIPLE),
                    questionRepository.findByAssessmentIdAndCourseArticleIdAndTypeAndActiveTrueOrderByOrdinalAsc(
                            assessmentId,
                            context.courseArticleId(),
                            QuestionTypeSupport.TYPE_MULTIPLE
                    ).size(),
                    input.multipleAnswerQuestionCount()
            );
            requireEnoughQuestions(
                    articleRuleTarget(assessmentId, context),
                    QuestionTypeSupport.label(QuestionTypeSupport.TYPE_MATCHING),
                    questionRepository.findByAssessmentIdAndCourseArticleIdAndTypeAndActiveTrueOrderByOrdinalAsc(
                            assessmentId,
                            context.courseArticleId(),
                            QuestionTypeSupport.TYPE_MATCHING
                    ).size(),
                    input.matchingQuestionCount()
            );
            requireEnoughQuestions(
                    articleRuleTarget(assessmentId, context),
                    QuestionTypeSupport.label(QuestionTypeSupport.TYPE_TEXT),
                    questionRepository.findByAssessmentIdAndCourseArticleIdAndTypeAndActiveTrueOrderByOrdinalAsc(
                            assessmentId,
                            context.courseArticleId(),
                            QuestionTypeSupport.TYPE_TEXT
                    ).size(),
                    input.textQuestionCount()
            );
            return;
        }

        requireEnoughQuestions(
                topicRuleTarget(assessmentId, context),
                "any",
                questionRepository.findByTopicIdAndAssessmentIdIsNullAndActiveTrueOrderByOrdinalAsc(context.topicId()).size(),
                input.questionCount()
        );
        requireEnoughQuestions(
                topicRuleTarget(assessmentId, context),
                QuestionTypeSupport.label(QuestionTypeSupport.TYPE_SINGLE),
                questionRepository.findByTopicIdAndAssessmentIdIsNullAndTypeAndActiveTrueOrderByOrdinalAsc(context.topicId(), QuestionTypeSupport.TYPE_SINGLE).size(),
                input.singleAnswerQuestionCount()
        );
        requireEnoughQuestions(
                topicRuleTarget(assessmentId, context),
                QuestionTypeSupport.label(QuestionTypeSupport.TYPE_MULTIPLE),
                questionRepository.findByTopicIdAndAssessmentIdIsNullAndTypeAndActiveTrueOrderByOrdinalAsc(context.topicId(), QuestionTypeSupport.TYPE_MULTIPLE).size(),
                input.multipleAnswerQuestionCount()
        );
        requireEnoughQuestions(
                topicRuleTarget(assessmentId, context),
                QuestionTypeSupport.label(QuestionTypeSupport.TYPE_MATCHING),
                questionRepository.findByTopicIdAndAssessmentIdIsNullAndTypeAndActiveTrueOrderByOrdinalAsc(context.topicId(), QuestionTypeSupport.TYPE_MATCHING).size(),
                input.matchingQuestionCount()
        );
        requireEnoughQuestions(
                topicRuleTarget(assessmentId, context),
                QuestionTypeSupport.label(QuestionTypeSupport.TYPE_TEXT),
                questionRepository.findByTopicIdAndAssessmentIdIsNullAndTypeAndActiveTrueOrderByOrdinalAsc(context.topicId(), QuestionTypeSupport.TYPE_TEXT).size(),
                input.textQuestionCount()
        );
    }

    private static AssessmentQuestionSelectionRule articleRuleTarget(Integer assessmentId,
                                                               SelectionRuleContext context) {
        AssessmentQuestionSelectionRule rule = new AssessmentQuestionSelectionRule();
        rule.setAssessmentId(assessmentId);
        rule.setCourseArticleId(context.courseArticleId());
        return rule;
    }

    private void requireAssignmentScope(int scope,
                                        Integer courseVersionId,
                                        Integer courseArticleId,
                                        Integer mentoringAssignmentId) {
        if (scope < 1 || scope > 4) {
            throw new IllegalArgumentException("Scope must be between 1 and 4.");
        }
        if (scope == 1 && (courseVersionId != null || courseArticleId != null || mentoringAssignmentId != null)) {
            throw new IllegalArgumentException("Global assessment assignment must not have course targets.");
        }
        if (scope == 2) {
            if (courseVersionId == null || courseArticleId != null || mentoringAssignmentId != null) {
                throw new IllegalArgumentException("Course assessment assignment requires CourseVersionId only.");
            }
            if (!courseVersionRepository.existsById(courseVersionId)) {
                throw new IllegalArgumentException("Course version not found: " + courseVersionId);
            }
        }
        if (scope == 3) {
            if (courseArticleId == null || courseVersionId != null || mentoringAssignmentId != null) {
                throw new IllegalArgumentException("Article assessment assignment requires CourseArticleId only.");
            }
            if (!articleRepository.existsById(courseArticleId)) {
                throw new IllegalArgumentException("Course article not found: " + courseArticleId);
            }
        }
        if (scope == 4) {
            if (mentoringAssignmentId == null || courseVersionId != null || courseArticleId != null) {
                throw new IllegalArgumentException("Team assessment assignment requires MentoringAssignmentId only.");
            }
            if (!mentoringAssignmentRepository.existsById(mentoringAssignmentId)) {
                throw new IllegalArgumentException("Mentoring assignment not found: " + mentoringAssignmentId);
            }
        }
    }

    private void requireAssignmentUnique(Integer assessmentId,
                                         int scope,
                                         Integer courseVersionId,
                                         Integer courseArticleId,
                                         Integer mentoringAssignmentId) {
        boolean exists = switch (scope) {
            case 1 -> assessmentAssignmentRepository.existsByAssessmentIdAndScope(assessmentId, scope);
            case 2 -> assessmentAssignmentRepository.existsByAssessmentIdAndCourseVersionId(assessmentId, courseVersionId);
            case 3 -> assessmentAssignmentRepository.existsByAssessmentIdAndCourseArticleId(assessmentId, courseArticleId);
            case 4 -> assessmentAssignmentRepository.existsByAssessmentIdAndMentoringAssignmentId(assessmentId, mentoringAssignmentId);
            default -> false;
        };
        if (exists) {
            throw new AuthConflictException("Assessment assignment already exists for this scope and target.");
        }
    }

    private void requireAssignmentUnique(Integer assessmentId,
                                         int scope,
                                         Integer courseVersionId,
                                         Integer courseArticleId,
                                         Integer mentoringAssignmentId,
                                         Integer excludedAssignmentId) {
        boolean exists = switch (scope) {
            case 1 -> assessmentAssignmentRepository.existsByAssessmentIdAndScopeAndIdNot(assessmentId, scope, excludedAssignmentId);
            case 2 -> assessmentAssignmentRepository.existsByAssessmentIdAndCourseVersionIdAndIdNot(assessmentId, courseVersionId, excludedAssignmentId);
            case 3 -> assessmentAssignmentRepository.existsByAssessmentIdAndCourseArticleIdAndIdNot(assessmentId, courseArticleId, excludedAssignmentId);
            case 4 -> assessmentAssignmentRepository.existsByAssessmentIdAndMentoringAssignmentIdAndIdNot(assessmentId, mentoringAssignmentId, excludedAssignmentId);
            default -> false;
        };
        if (exists) {
            throw new AuthConflictException("Assessment assignment already exists for this scope and target.");
        }
    }

    private static void requireAssignmentTimeRange(Instant availableFromUtc, Instant availableUntilUtc) {
        if (availableFromUtc == null || availableUntilUtc == null) {
            throw new IllegalArgumentException("AvailableFromUtc and AvailableUntilUtc are required.");
        }
        if (!availableFromUtc.isBefore(availableUntilUtc)) {
            throw new IllegalArgumentException("AvailableFromUtc must be before AvailableUntilUtc.");
        }
    }

    private static void requireAssignmentAvailable(AssessmentAssignment assignment) {
        Instant now = Instant.now();
        if (assignment.getStatus() != 2) {
            throw new IllegalArgumentException("Assessment assignment is not active: " + assignment.getId());
        }
        if (now.isBefore(assignment.getAvailableFromUtc()) || !now.isBefore(assignment.getAvailableUntilUtc())) {
            throw new IllegalArgumentException("Assessment assignment is not available now: " + assignment.getId());
        }
    }

    private void requireEnrollmentBelongsToPerson(MentoringAssignmentEnrollment enrollment, Integer personId) {
        boolean belongsToPerson = teamMembershipRepository.findById(enrollment.getTeamMembershipId())
                .map(teamMembership -> Objects.equals(teamMembership.getPersonId(), personId))
                .orElse(false);
        if (!belongsToPerson) {
            throw new IllegalArgumentException(
                    "Mentoring assignment enrollment does not belong to person: " + enrollment.getId()
            );
        }
    }

    private void requireEnrollmentMatchesAssignment(MentoringAssignmentEnrollment enrollment,
                                                    AssessmentAssignment assignment) {
        if (assignment.getMentoringAssignmentId() != null
                && !Objects.equals(assignment.getMentoringAssignmentId(), enrollment.getMentoringAssignmentId())) {
            throw new IllegalArgumentException(
                    "Mentoring assignment enrollment does not match assessment assignment: " + enrollment.getId()
            );
        }

        var mentoringAssignment = mentoringAssignmentRepository.findById(enrollment.getMentoringAssignmentId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Mentoring assignment not found: " + enrollment.getMentoringAssignmentId()
                ));
        if (assignment.getCourseVersionId() != null
                && mentoringAssignment.getCourseVersionId() != null
                && !Objects.equals(assignment.getCourseVersionId(), mentoringAssignment.getCourseVersionId())) {
            throw new IllegalArgumentException(
                    "Enrollment course version does not match assessment assignment: " + enrollment.getId()
            );
        }
        if (assignment.getCourseArticleId() != null) {
            var article = articleRepository.findById(assignment.getCourseArticleId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Course article not found: " + assignment.getCourseArticleId()
                    ));
            if (article.getSkillMembershipId() != null
                    && !Objects.equals(article.getSkillMembershipId(), mentoringAssignment.getSkillMembershipId())) {
                throw new IllegalArgumentException(
                        "Enrollment mentor does not match article assessment assignment: " + enrollment.getId()
                );
            }
            if (article.getCourseVersionId() != null
                    && mentoringAssignment.getCourseVersionId() != null
                    && !Objects.equals(article.getCourseVersionId(), mentoringAssignment.getCourseVersionId())) {
                throw new IllegalArgumentException(
                        "Enrollment course version does not match article assessment assignment: " + enrollment.getId()
                );
            }
        }
    }

    private static void requireAtMostOneFilter(String target, Object... filters) {
        long supplied = java.util.Arrays.stream(filters).filter(Objects::nonNull).count();
        if (supplied > 1) {
            throw new IllegalArgumentException("Only one " + target + " filter may be supplied.");
        }
    }

    private static int normalizeStatus(Integer status, int min, int max, int defaultStatus) {
        int actual = status == null || status == 0 ? defaultStatus : status;
        if (actual < min || actual > max) {
            throw new IllegalArgumentException("Status must be between " + min + " and " + max + ".");
        }
        return actual;
    }

    private boolean questionBelongsToAssignmentAssessment(Question question, AssessmentAssignment assignment) {
        if (Objects.equals(question.getAssessmentId(), assignment.getAssessmentId())) {
            return true;
        }
        if (question.getAssessmentId() != null || question.getTopicId() == null) {
            return false;
        }
        return selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assignment.getAssessmentId())
                .stream()
                .anyMatch(rule -> Objects.equals(rule.getTopicId(), question.getTopicId()));
    }

    public record AssessmentAttemptQuestionSet(AssessmentAttempt attempt, List<Question> questions) {
    }

    public record SelectionRuleInput(Integer courseArticleId,
                                     Integer topicId,
                                     int questionCount,
                                     int textQuestionCount,
                                     int singleAnswerQuestionCount,
                                     int multipleAnswerQuestionCount,
                                     int matchingQuestionCount,
                                     int ordinal) {
    }

    private List<Question> questionsForRule(AssessmentQuestionSelectionRule rule) {
        return rule.getTopicId() == null
                ? questionRepository.findByAssessmentIdAndCourseArticleIdAndActiveTrueOrderByOrdinalAsc(rule.getAssessmentId(), rule.getCourseArticleId())
                : questionRepository.findByTopicIdAndAssessmentIdIsNullAndActiveTrueOrderByOrdinalAsc(rule.getTopicId());
    }

    private List<Question> questionsForRule(AssessmentQuestionSelectionRule rule, int questionType) {
        return rule.getTopicId() == null
                ? questionRepository.findByAssessmentIdAndCourseArticleIdAndTypeAndActiveTrueOrderByOrdinalAsc(
                rule.getAssessmentId(),
                rule.getCourseArticleId(),
                questionType
        )
                : questionRepository.findByTopicIdAndAssessmentIdIsNullAndTypeAndActiveTrueOrderByOrdinalAsc(
                rule.getTopicId(),
                questionType
        );
    }

    private static AssessmentQuestionSelectionRule topicRuleTarget(Integer assessmentId, SelectionRuleContext context) {
        AssessmentQuestionSelectionRule rule = new AssessmentQuestionSelectionRule();
        rule.setAssessmentId(assessmentId);
        rule.setCourseArticleId(context.courseArticleId());
        rule.setTopicId(context.topicId());
        return rule;
    }

    private static List<Assessment> sortAssessments(List<Assessment> assessments) {
        return assessments.stream()
                .sorted(Comparator
                        .comparing((Assessment assessment) -> assessment.getTitle() == null
                                ? ""
                                : assessment.getTitle().toLowerCase(Locale.ROOT))
                        .thenComparing(Assessment::getId))
                .toList();
    }

    private record SelectionRuleContext(Integer courseArticleId, Integer topicId) {
    }
}
