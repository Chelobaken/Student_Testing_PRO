package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionOption;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.AssessmentQuestionSelectionRuleRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class QuestionService {

    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository optionRepository;
    private final AssessmentRepository assessmentRepository;
    private final ArticleRepository articleRepository;
    private final AssessmentQuestionSelectionRuleRepository selectionRuleRepository;
    private final TopicRepository topicRepository;
    private final QuestionDocxImportParser docxImportParser;

    @Transactional(readOnly = true)
    public List<Question> findAll(Integer assessmentId, Integer topicId) {
        if (assessmentId != null && topicId != null) {
            throw new IllegalArgumentException("Only one question filter may be supplied.");
        }
        if (topicId != null) {
            return questionRepository.findByTopicIdAndAssessmentIdIsNullOrderByOrdinalAsc(topicId);
        }
        if (assessmentId != null) {
            return questionRepository.findByAssessmentIdOrderByOrdinalAsc(assessmentId);
        }
        throw new IllegalArgumentException("Either assessmentId or topicId is required.");
    }

    @Transactional(readOnly = true)
    public Question get(Long id) {
        return questionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Question not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<QuestionOption> findOptions(Long questionId) {
        return optionRepository.findByAssessmentQuestionIdOrderByOrdinalAsc(questionId);
    }

    @Transactional(readOnly = true)
    public QuestionOption getOption(Long optionId) {
        return optionRepository.findById(optionId)
                .orElseThrow(() -> new IllegalArgumentException("Question option not found: " + optionId));
    }

    @Transactional
    public Question create(Integer assessmentId,
                           Integer courseArticleId,
                           Integer topicId,
                           int type,
                           String questionText,
                           BigDecimal points,
                           int ordinal,
                           String correctAnswer,
                           List<QuestionTypeSupport.MatchingPair> matchingPairs) {
        QuestionTarget target = resolveQuestionTarget(assessmentId, courseArticleId, topicId);
        QuestionContext context = resolveQuestionContext(courseArticleId, topicId);
        requireQuestionType(type);
        BigDecimal normalizedPoints = points == null ? BigDecimal.ONE : points;
        requireNonNegative(normalizedPoints, "Points");
        int normalizedOrdinal = Math.max(1, ordinal);
        if (ordinalExists(target.assessmentId(), context.topicId(), normalizedOrdinal, null)) {
            throw new AuthConflictException("Question ordinal already exists for target.");
        }

        Question question = new Question();
        question.setAssessmentId(target.assessmentId());
        question.setCourseArticleId(context.courseArticleId());
        question.setTopicId(context.topicId());
        question.setType(type);
        question.setQuestion(DepartmentService.requireText(questionText, "Question"));
        question.setPoints(normalizedPoints);
        question.setOrdinal(normalizedOrdinal);
        question.setCorrectAnswer(normalizeStoredCorrectAnswer(type, correctAnswer, matchingPairs));
        question.setActive(true);
        return questionRepository.save(question);
    }

    @Transactional
    public Question update(Long questionId,
                           Integer courseArticleId,
                           Integer topicId,
                           int type,
                           String questionText,
                           BigDecimal points,
                           int ordinal,
                           String correctAnswer,
                           List<QuestionTypeSupport.MatchingPair> matchingPairs,
                           boolean active) {
        Question question = get(questionId);
        if (question.getAssessmentId() != null && topicId != null) {
            throw new IllegalArgumentException("Assessment question cannot be moved into a topic question bank.");
        }
        QuestionContext context = resolveQuestionContext(courseArticleId, topicId);
        requireQuestionType(type);
        BigDecimal normalizedPoints = points == null ? BigDecimal.ONE : points;
        requireNonNegative(normalizedPoints, "Points");
        int normalizedOrdinal = Math.max(1, ordinal);
        if (ordinalExists(question.getAssessmentId(), context.topicId(), normalizedOrdinal, questionId)) {
            throw new AuthConflictException("Question ordinal already exists for target.");
        }

        question.setCourseArticleId(context.courseArticleId());
        question.setTopicId(context.topicId());
        question.setType(type);
        question.setQuestion(DepartmentService.requireText(questionText, "Question"));
        question.setPoints(normalizedPoints);
        question.setOrdinal(normalizedOrdinal);
        question.setCorrectAnswer(normalizeStoredCorrectAnswer(type, correctAnswer, matchingPairs));
        question.setActive(active);
        return question;
    }

    /**
     * Критерии оценивания свободного ответа (подсказка для ИИ и наставника).
     * Для вопросов с выбором и сопоставлением не хранятся.
     */
    @Transactional
    public Question updateGradingCriteria(Long questionId, String gradingCriteria) {
        Question question = get(questionId);
        String criteria = DepartmentService.trimToNull(gradingCriteria);
        if (criteria != null && criteria.length() > 4000) {
            throw new IllegalArgumentException("Grading criteria must be at most 4000 characters.");
        }
        question.setGradingCriteria(QuestionTypeSupport.isText(question.getType()) ? criteria : null);
        return question;
    }

    @Transactional
    public QuestionOption addOption(Long questionId, String text, int ordinal, boolean correct) {
        Question question = get(questionId);
        requireSelectableQuestion(question);
        requireSingleChoiceHasOnlyOneCorrectOption(question, null, correct);
        int normalizedOrdinal = Math.max(1, ordinal);
        if (optionRepository.existsByAssessmentQuestionIdAndOrdinal(questionId, normalizedOrdinal)) {
            throw new AuthConflictException("Question option ordinal already exists: " + questionId + "/" + normalizedOrdinal);
        }

        QuestionOption option = new QuestionOption();
        option.setAssessmentQuestionId(questionId);
        option.setText(DepartmentService.requireText(text, "Text"));
        option.setOrdinal(normalizedOrdinal);
        option.setCorrect(correct);
        return optionRepository.save(option);
    }

    @Transactional
    public QuestionOption updateOption(Long optionId, String text, int ordinal, boolean correct) {
        QuestionOption option = getOption(optionId);
        Question question = get(option.getAssessmentQuestionId());
        requireSelectableQuestion(question);
        requireSingleChoiceHasOnlyOneCorrectOption(question, optionId, correct);
        int normalizedOrdinal = Math.max(1, ordinal);
        if (optionRepository.existsByAssessmentQuestionIdAndOrdinalAndIdNot(option.getAssessmentQuestionId(), normalizedOrdinal, optionId)) {
            throw new AuthConflictException("Question option ordinal already exists: " + option.getAssessmentQuestionId() + "/" + normalizedOrdinal);
        }

        option.setText(DepartmentService.requireText(text, "Text"));
        option.setOrdinal(normalizedOrdinal);
        option.setCorrect(correct);
        return option;
    }

    @Transactional
    public Question setActive(Long questionId, boolean active) {
        Question question = get(questionId);
        question.setActive(active);
        return question;
    }

    @Transactional
    public QuestionImportResult importDocx(Integer assessmentId, Integer courseArticleId, Integer topicId, MultipartFile file) {
        QuestionTarget target = resolveQuestionTarget(assessmentId, courseArticleId, topicId);
        Assessment assessment = target.assessmentId() == null
                ? null
                : assessmentRepository.findById(target.assessmentId())
                  .orElseThrow(() -> new IllegalArgumentException("Assessment not found: " + target.assessmentId()));
        QuestionContext context = resolveQuestionContext(courseArticleId, topicId);
        requireDocxFile(file);

        List<QuestionDocxImportParser.ParsedQuestion> parsedQuestions;
        try {
            parsedQuestions = docxImportParser.parse(file.getInputStream());
        } catch (IOException error) {
            throw new IllegalArgumentException("Failed to read DOCX file.", error);
        }

        int nextOrdinal = nextOrdinal(target.assessmentId(), context.topicId());
        List<Question> savedQuestions = new ArrayList<>();
        int importedOptions = 0;

        for (QuestionDocxImportParser.ParsedQuestion parsedQuestion : parsedQuestions) {
            Question question = new Question();
            question.setAssessmentId(target.assessmentId());
            question.setCourseArticleId(context.courseArticleId());
            question.setTopicId(context.topicId());
            question.setType(parsedQuestion.type());
            question.setQuestion(DepartmentService.requireText(parsedQuestion.question(), "Question"));
            question.setPoints(parsedQuestion.points());
            question.setOrdinal(nextOrdinal++);
            question.setCorrectAnswer(normalizeStoredCorrectAnswer(
                    parsedQuestion.type(),
                    parsedQuestion.correctAnswer(),
                    parsedQuestion.matchingPairs()
            ));
            question.setActive(true);
            question = questionRepository.save(question);
            savedQuestions.add(question);

            int optionOrdinal = 1;
            for (QuestionDocxImportParser.ParsedOption parsedOption : parsedQuestion.options()) {
                QuestionOption option = new QuestionOption();
                option.setAssessmentQuestionId(question.getId());
                option.setText(DepartmentService.requireText(parsedOption.text(), "Text"));
                option.setOrdinal(optionOrdinal++);
                option.setCorrect(parsedOption.correct());
                optionRepository.save(option);
                importedOptions++;
            }
        }

        if (assessment != null && selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assessment.getId()).isEmpty()) {
            assessment.setQuestionCount(Math.max(1, (int) questionRepository.countByAssessmentId(assessment.getId())));
        }
        return new QuestionImportResult(savedQuestions, importedOptions);
    }


    private void requireSelectableQuestion(Question question) {
        if (!QuestionTypeSupport.usesSelectableOptions(question.getType())) {
            throw new IllegalArgumentException("Options can be edited only for single-choice and multiple-choice questions.");
        }
    }

    private void requireSingleChoiceHasOnlyOneCorrectOption(Question question, Long editedOptionId, boolean newCorrectValue) {
        if (!QuestionTypeSupport.isSingleChoice(question.getType()) || !newCorrectValue) {
            return;
        }

        boolean anotherCorrectOptionExists = optionRepository.findByAssessmentQuestionIdOrderByOrdinalAsc(question.getId())
                .stream()
                .anyMatch(option -> option.isCorrect() && (editedOptionId == null || !editedOptionId.equals(option.getId())));
        if (anotherCorrectOptionExists) {
            throw new IllegalArgumentException("Single-choice question can contain only one correct option.");
        }
    }

    private QuestionTarget resolveQuestionTarget(Integer assessmentId, Integer courseArticleId, Integer topicId) {
        if (assessmentId != null && topicId != null) {
            throw new IllegalArgumentException("Question cannot belong to a assessment and topic bank at the same time.");
        }
        if (assessmentId != null) {
            if (!assessmentRepository.existsById(assessmentId)) {
                throw new IllegalArgumentException("Assessment not found: " + assessmentId);
            }
            return new QuestionTarget(assessmentId);
        }
        if (topicId != null) {
            QuestionContext context = resolveQuestionContext(courseArticleId, topicId);
            if (context.topicId() == null) {
                throw new IllegalArgumentException("TopicId is required for topic question bank.");
            }
            return new QuestionTarget(null);
        }
        throw new IllegalArgumentException("Either assessmentId or topicId is required.");
    }

    private QuestionContext resolveQuestionContext(Integer courseArticleId, Integer topicId) {
        if (topicId == null) {
            requireArticleExists(courseArticleId);
            return new QuestionContext(courseArticleId, null);
        }

        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new IllegalArgumentException("Topic not found: " + topicId));
        Integer resolvedArticleId = topic.getCourseArticleId();
        if (resolvedArticleId != null) {
            requireArticleExists(resolvedArticleId);
        }
        if (courseArticleId != null && resolvedArticleId != null && !courseArticleId.equals(resolvedArticleId)) {
            throw new IllegalArgumentException("Topic " + topicId + " does not belong to article " + courseArticleId + ".");
        }
        Integer effectiveArticleId = courseArticleId != null ? courseArticleId : resolvedArticleId;
        requireArticleExists(effectiveArticleId);
        return new QuestionContext(effectiveArticleId, topic.getId());
    }

    private void requireArticleExists(Integer courseArticleId) {
        if (courseArticleId != null && !articleRepository.existsById(courseArticleId)) {
            throw new IllegalArgumentException("Course article not found: " + courseArticleId);
        }
    }

    private boolean ordinalExists(Integer assessmentId, Integer topicId, int ordinal, Long excludedQuestionId) {
        if (assessmentId != null) {
            return excludedQuestionId == null
                    ? questionRepository.existsByAssessmentIdAndOrdinal(assessmentId, ordinal)
                    : questionRepository.existsByAssessmentIdAndOrdinalAndIdNot(assessmentId, ordinal, excludedQuestionId);
        }
        if (topicId == null) {
            throw new IllegalArgumentException("TopicId is required for topic question bank.");
        }
        return excludedQuestionId == null
                ? questionRepository.existsByTopicIdAndAssessmentIdIsNullAndOrdinal(topicId, ordinal)
                : questionRepository.existsByTopicIdAndAssessmentIdIsNullAndOrdinalAndIdNot(topicId, ordinal, excludedQuestionId);
    }

    private int nextOrdinal(Integer assessmentId, Integer topicId) {
        if (assessmentId != null) {
            return questionRepository.findMaxOrdinalByAssessmentId(assessmentId) + 1;
        }
        if (topicId == null) {
            throw new IllegalArgumentException("TopicId is required for topic question bank.");
        }
        return questionRepository.findMaxOrdinalByTopicId(topicId) + 1;
    }

    private static void requireQuestionType(int type) {
        if (!QuestionTypeSupport.isSupported(type)) {
            throw new IllegalArgumentException("Question type must be between 1 and 4.");
        }
    }

    private static String normalizeStoredCorrectAnswer(int type,
                                                       String correctAnswer,
                                                       List<QuestionTypeSupport.MatchingPair> matchingPairs) {
        if (QuestionTypeSupport.isMatching(type)) {
            List<QuestionTypeSupport.MatchingPair> normalizedPairs = normalizeMatchingPairs(matchingPairs);
            if (normalizedPairs.size() < 2) {
                throw new IllegalArgumentException("Matching question must contain at least two pairs.");
            }
            return QuestionTypeSupport.serializeMatchingPairs(normalizedPairs);
        }

        if (QuestionTypeSupport.isText(type)) {
            String normalizedCorrectAnswer = DepartmentService.trimToNull(correctAnswer);
            if (normalizedCorrectAnswer == null) {
                throw new IllegalArgumentException("Text question must contain at least one accepted answer.");
            }
            return normalizedCorrectAnswer;
        }

        return null;
    }

    private static List<QuestionTypeSupport.MatchingPair> normalizeMatchingPairs(List<QuestionTypeSupport.MatchingPair> matchingPairs) {
        if (matchingPairs == null || matchingPairs.isEmpty()) {
            return List.of();
        }

        List<QuestionTypeSupport.MatchingPair> normalizedPairs = new ArrayList<>();
        java.util.Set<String> normalizedLeftValues = new java.util.HashSet<>();
        java.util.Set<String> normalizedRightValues = new java.util.HashSet<>();
        int nextOrdinal = 1;

        for (QuestionTypeSupport.MatchingPair rawPair : matchingPairs) {
            if (rawPair == null) {
                continue;
            }
            String left = DepartmentService.trimToNull(rawPair.left());
            String right = DepartmentService.trimToNull(rawPair.right());
            if (left == null && right == null) {
                continue;
            }
            if (left == null || right == null) {
                throw new IllegalArgumentException("Matching pair must contain both left and right values.");
            }

            String normalizedLeft = QuestionTypeSupport.normalizeComparable(left);
            String normalizedRight = QuestionTypeSupport.normalizeComparable(right);
            if (normalizedLeft == null || normalizedRight == null) {
                throw new IllegalArgumentException("Matching pair values must not be blank.");
            }
            if (!normalizedLeftValues.add(normalizedLeft)) {
                throw new IllegalArgumentException("Matching pair left values must be unique.");
            }
            if (!normalizedRightValues.add(normalizedRight)) {
                throw new IllegalArgumentException("Matching pair right values must be unique.");
            }

            int ordinal = rawPair.ordinal() > 0 ? rawPair.ordinal() : nextOrdinal;
            normalizedPairs.add(new QuestionTypeSupport.MatchingPair(ordinal, left, right));
            nextOrdinal++;
        }

        return normalizedPairs.stream()
                .sorted(java.util.Comparator.comparingInt(QuestionTypeSupport.MatchingPair::ordinal))
                .toList();
    }

    private static void requireNonNegative(BigDecimal value, String field) {
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(field + " must be non-negative.");
        }
    }

    private static void requireDocxFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("DOCX file is required.");
        }

        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".docx")) {
            throw new IllegalArgumentException("Only .docx files are supported.");
        }
    }

    public record QuestionImportResult(List<Question> questions, int importedOptions) {
    }

    private record QuestionTarget(Integer assessmentId) {
    }

    private record QuestionContext(Integer courseArticleId, Integer topicId) {
    }
}
