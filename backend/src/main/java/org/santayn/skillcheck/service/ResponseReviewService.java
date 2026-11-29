package org.santayn.skillcheck.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.question.ResponseReview;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.service.ai.TextAnswerGradingService;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Проверка ответов наставником: очередь «На проверку», ручная оценка, подтверждение оценки ИИ
 * и повторная проверка ИИ. Каждое изменение пересчитывает итоговый балл попытки.
 */
@Service
public class ResponseReviewService {

    private static final int MAX_QUEUE_SIZE = 200;

    private final QuestionResponseRepository responseRepository;
    private final QuestionRepository questionRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentAssignmentRepository assignmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final PersonRepository personRepository;
    private final MentorAssessmentScopeService assessmentScopeService;
    private final AttemptScoreService attemptScoreService;
    private final TextAnswerGradingService gradingService;
    private final ObjectMapper objectMapper;

    public ResponseReviewService(QuestionResponseRepository responseRepository,
                                 QuestionRepository questionRepository,
                                 AssessmentAttemptRepository attemptRepository,
                                 AssessmentAssignmentRepository assignmentRepository,
                                 AssessmentRepository assessmentRepository,
                                 PersonRepository personRepository,
                                 MentorAssessmentScopeService assessmentScopeService,
                                 AttemptScoreService attemptScoreService,
                                 TextAnswerGradingService gradingService,
                                 ObjectMapper objectMapper) {
        this.responseRepository = responseRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.assignmentRepository = assignmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.personRepository = personRepository;
        this.assessmentScopeService = assessmentScopeService;
        this.attemptScoreService = attemptScoreService;
        this.gradingService = gradingService;
        this.objectMapper = objectMapper;
    }

    /**
     * @param mentorPersonId наставник; null — администратор (видит все ассессменты)
     * @param status          needs_mentor | ai_pending | ai_graded | mentor_confirmed | all
     */
    @Transactional(readOnly = true)
    public ReviewQueue queue(Integer mentorPersonId, String status, Integer assessmentId) {
        Set<Integer> assessmentIds = mentorPersonId == null
                ? assessmentScopeService.allAssessmentIds()
                : assessmentScopeService.mentorAssessmentIds(mentorPersonId);
        if (assessmentId != null) {
            if (!assessmentIds.contains(assessmentId)) {
                throw new AccessDeniedException("Assessment does not belong to current mentor.");
            }
            assessmentIds = Set.of(assessmentId);
        }
        Map<String, Long> counts = new HashMap<>();
        for (String name : List.of("needs_mentor", "ai_pending", "ai_graded", "mentor_confirmed")) {
            counts.put(name, 0L);
        }
        if (assessmentIds.isEmpty()) {
            return new ReviewQueue(List.of(), counts);
        }
        List<Integer> countedStatuses = List.of(
                ResponseReview.NEEDS_MENTOR,
                ResponseReview.AI_PENDING,
                ResponseReview.AI_GRADED,
                ResponseReview.MENTOR_CONFIRMED
        );
        for (Object[] row : responseRepository.countForReview(countedStatuses, assessmentIds)) {
            counts.put(ResponseReview.name(((Number) row[0]).intValue()), ((Number) row[1]).longValue());
        }

        List<Integer> statuses = statusesFor(status);
        Map<Integer, String> assessmentNames = new HashMap<>();
        Map<Integer, String> personNames = new HashMap<>();
        List<ReviewItem> items = responseRepository.findForReview(statuses, assessmentIds, PageRequest.of(0, MAX_QUEUE_SIZE))
                .stream()
                .map(response -> toItem(response, assessmentNames, personNames))
                .filter(java.util.Objects::nonNull)
                .toList();
        return new ReviewQueue(items, counts);
    }

    @Transactional
    public ReviewItem grade(Integer mentorPersonId, Integer gradedByPersonId, Long responseId,
                            BigDecimal awardedPoints, String comment) {
        QuestionResponse response = requireReviewable(mentorPersonId, responseId);
        Question question = requireQuestion(response);
        BigDecimal maxPoints = question.getPoints() == null ? BigDecimal.ONE : question.getPoints();
        if (awardedPoints == null || awardedPoints.signum() < 0 || awardedPoints.compareTo(maxPoints) > 0) {
            throw new IllegalArgumentException("Баллы должны быть от 0 до " + maxPoints.stripTrailingZeros().toPlainString() + ".");
        }
        BigDecimal points = awardedPoints.setScale(2, RoundingMode.HALF_UP);
        response.setAwardedPoints(points);
        response.setCorrect(points.compareTo(maxPoints) == 0);
        response.setGradedBy(ResponseReview.GRADED_BY_MENTOR);
        response.setReviewStatus(ResponseReview.MENTOR_CONFIRMED);
        response.setMentorComment(truncate(DepartmentService.trimToNull(comment), 2000));
        response.setGradedByPersonId(gradedByPersonId);
        response.setGradedAtUtc(Instant.now());
        attemptScoreService.recalculateIfCompleted(response.getAssessmentAttemptId());
        return toItem(response, new HashMap<>(), new HashMap<>());
    }

    /** Подтвердить баллы как есть (оценку ИИ или правил). */
    @Transactional
    public ReviewItem accept(Integer mentorPersonId, Integer gradedByPersonId, Long responseId) {
        QuestionResponse response = requireReviewable(mentorPersonId, responseId);
        if (response.reviewStatusOrNone() == ResponseReview.AI_PENDING) {
            throw new IllegalArgumentException("Ответ ещё проверяется ИИ — дождитесь оценки или поставьте баллы вручную.");
        }
        response.setReviewStatus(ResponseReview.MENTOR_CONFIRMED);
        response.setGradedByPersonId(gradedByPersonId);
        response.setGradedAtUtc(Instant.now());
        return toItem(response, new HashMap<>(), new HashMap<>());
    }

    /** Отправить ответ на повторную проверку ИИ (например, после правки критериев). */
    @Transactional
    public ReviewItem regrade(Integer mentorPersonId, Long responseId) {
        QuestionResponse response = requireReviewable(mentorPersonId, responseId);
        Question question = requireQuestion(response);
        if (!QuestionTypeSupport.isText(question.getType())) {
            throw new IllegalArgumentException("ИИ проверяет только вопросы со свободным ответом.");
        }
        if (DepartmentService.trimToNull(response.getAnswerText()) == null) {
            throw new IllegalArgumentException("Сотрудник не дал ответа — проверять нечего.");
        }
        gradingService.requestRegrade(response);
        return toItem(response, new HashMap<>(), new HashMap<>());
    }

    private QuestionResponse requireReviewable(Integer mentorPersonId, Long responseId) {
        QuestionResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new ResourceNotFoundException("Question response not found: " + responseId));
        AssessmentAttempt attempt = attemptRepository.findById(response.getAssessmentAttemptId())
                .orElseThrow(() -> new ResourceNotFoundException("Assessment attempt not found: " + response.getAssessmentAttemptId()));
        if (attempt.getStatus() != 2) {
            throw new IllegalArgumentException("Попытка ещё не завершена.");
        }
        if (mentorPersonId != null) {
            Integer assessmentId = assignmentRepository.findById(attempt.getAssessmentAssignmentId())
                    .map(AssessmentAssignment::getAssessmentId)
                    .orElse(null);
            if (assessmentId == null || !assessmentScopeService.mentorAssessmentIds(mentorPersonId).contains(assessmentId)) {
                throw new AccessDeniedException("Assessment does not belong to current mentor.");
            }
        }
        return response;
    }

    private Question requireQuestion(QuestionResponse response) {
        return questionRepository.findById(response.getAssessmentQuestionId())
                .orElseThrow(() -> new ResourceNotFoundException("Question not found: " + response.getAssessmentQuestionId()));
    }

    private ReviewItem toItem(QuestionResponse response, Map<Integer, String> assessmentNames, Map<Integer, String> personNames) {
        Question question = questionRepository.findById(response.getAssessmentQuestionId()).orElse(null);
        AssessmentAttempt attempt = attemptRepository.findById(response.getAssessmentAttemptId()).orElse(null);
        if (question == null || attempt == null) {
            return null;
        }
        Integer assessmentId = assignmentRepository.findById(attempt.getAssessmentAssignmentId())
                .map(AssessmentAssignment::getAssessmentId)
                .orElse(null);
        String assessmentName = assessmentId == null ? null : assessmentNames.computeIfAbsent(assessmentId, id -> assessmentRepository.findById(id)
                .map(Assessment::getTitle)
                .orElse("Ассессмент #" + id));
        String employeeName = personNames.computeIfAbsent(attempt.getPersonId(), id -> personRepository.findById(id)
                .map(ResponseReviewService::fullName)
                .orElse("Сотрудник #" + id));
        JsonNode details = readDetails(response.getAiDetailsJson());
        return new ReviewItem(
                response.getId(),
                attempt.getId(),
                assessmentId,
                assessmentName,
                attempt.getPersonId(),
                employeeName,
                question.getId(),
                question.getType(),
                question.getQuestion(),
                question.getPoints(),
                question.getCorrectAnswer(),
                question.getGradingCriteria(),
                response.getAnswerText(),
                response.getAwardedPoints(),
                Boolean.TRUE.equals(response.getCorrect()),
                ResponseReview.name(response.reviewStatusOrNone()),
                ResponseReview.gradedByName(response.getGradedBy()),
                response.getAiScore(),
                response.getAiConfidence(),
                response.getAiFeedback(),
                strings(details, "matched"),
                strings(details, "missing"),
                details != null && details.path("suspicious").asBoolean(false),
                response.getMentorComment(),
                attempt.getCompletedAt()
        );
    }

    private JsonNode readDetails(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception error) {
            return null;
        }
    }

    private static List<String> strings(JsonNode details, String field) {
        List<String> values = new ArrayList<>();
        if (details != null) {
            details.path(field).forEach(item -> values.add(item.asText()));
        }
        return values;
    }

    static List<Integer> statusesFor(String status) {
        String value = status == null ? "needs_mentor" : status.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "ai_pending" -> List.of(ResponseReview.AI_PENDING);
            case "ai_graded" -> List.of(ResponseReview.AI_GRADED);
            case "mentor_confirmed" -> List.of(ResponseReview.MENTOR_CONFIRMED);
            case "all" -> List.of(
                    ResponseReview.NEEDS_MENTOR,
                    ResponseReview.AI_PENDING,
                    ResponseReview.AI_GRADED,
                    ResponseReview.MENTOR_CONFIRMED
            );
            default -> List.of(ResponseReview.NEEDS_MENTOR);
        };
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private static String fullName(Person person) {
        return Stream.of(person.getLastName(), person.getFirstName())
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" "));
    }

    public record ReviewQueue(List<ReviewItem> items, Map<String, Long> counts) {
    }

    public record ReviewItem(Long responseId,
                             Integer attemptId,
                             Integer assessmentId,
                             String assessmentName,
                             Integer employeeId,
                             String employeeName,
                             Long questionId,
                             int questionType,
                             String questionText,
                             BigDecimal questionPoints,
                             String correctAnswer,
                             String gradingCriteria,
                             String answerText,
                             BigDecimal awardedPoints,
                             boolean correct,
                             String reviewStatus,
                             String gradedBy,
                             BigDecimal aiScore,
                             BigDecimal aiConfidence,
                             String aiFeedback,
                             List<String> matched,
                             List<String> missing,
                             boolean suspicious,
                             String mentorComment,
                             Instant completedAt) {
    }
}
