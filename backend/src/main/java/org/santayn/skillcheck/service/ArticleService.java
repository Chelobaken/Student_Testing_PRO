package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.ai.AiJobType;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleAssignment;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.repository.AiJobRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.ArticleAssessmentLinkRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.EmployeeArticleProgressRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentQuestionSelectionRuleRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ArticleService {

    /** Типы ИИ-задач, у которых targetId — id статьи. */
    private static final List<String> ARTICLE_AI_JOB_TYPES = List.of(
            AiJobType.ARTICLE_SCAN,
            AiJobType.PRESENTATION_OUTLINE,
            AiJobType.PRESENTATION_BUILD,
            AiJobType.IMAGE_GENERATION
    );

    private final ArticleRepository articleRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final SkillMembershipRepository skillMembershipRepository;
    private final AssessmentRepository assessmentRepository;
    private final ArticleAssessmentLinkService articleAssessmentLinkService;
    private final ArticleMaterialService articleMaterialService;
    private final ArticleAssessmentLinkRepository articleAssessmentLinkRepository;
    private final ArticleAssignmentRepository articleAssignmentRepository;
    private final EmployeeArticleProgressRepository employeeArticleProgressRepository;
    private final TopicRepository topicRepository;
    private final QuestionRepository questionRepository;
    private final AssessmentAssignmentRepository assessmentAssignmentRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final AssessmentQuestionSelectionRuleRepository selectionRuleRepository;
    private final AiJobRepository aiJobRepository;

    @Transactional(readOnly = true)
    public List<Article> findAll(Integer skillId, Integer skillMembershipId, Integer courseVersionId) {
        if (skillMembershipId != null) {
            return articleRepository.findBySkillMembershipIdOrderByOrdinalAsc(skillMembershipId);
        }
        if (skillId != null) {
            return articleRepository.findBySkillIdOrderByOrdinalAsc(skillId);
        }
        if (courseVersionId != null) {
            return articleRepository.findByCourseVersionIdOrderByOrdinalAsc(courseVersionId);
        }
        return articleRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Article get(Integer id) {
        return articleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + id));
    }

    @Transactional
    public Article create(Integer skillId,
                          Integer skillMembershipId,
                          Integer courseVersionId,
                          int ordinal,
                          String title,
                          String description,
                          String contentFolderKey,
                          Integer linkedAssessmentId,
                          boolean publicVisible) {
        return create(skillId, skillMembershipId, courseVersionId, ordinal, title, description,
                contentFolderKey, linkedAssessmentId, publicVisible, null);
    }

    /** @param body текст статьи в Markdown; null — без текста */
    @Transactional
    public Article create(Integer skillId,
                          Integer skillMembershipId,
                          Integer courseVersionId,
                          int ordinal,
                          String title,
                          String description,
                          String contentFolderKey,
                          Integer linkedAssessmentId,
                          boolean publicVisible,
                          String body) {
        ArticlePlacement placement = resolvePlacement(skillId, skillMembershipId, courseVersionId);
        requireLinkedAssessment(linkedAssessmentId);
        int normalizedOrdinal = Math.max(1, ordinal);
        requireArticleOrdinalAvailable(
                placement.skillMembershipId(),
                placement.courseVersionId(),
                normalizedOrdinal,
                null
        );

        Article article = new Article();
        article.setSkillId(placement.skillId());
        article.setSkillMembershipId(placement.skillMembershipId());
        article.setCourseVersionId(placement.courseVersionId());
        article.setOrdinal(normalizedOrdinal);
        article.setTitle(DepartmentService.requireText(title, "Title"));
        article.setDescription(DepartmentService.trimToNull(description));
        article.setContentFolderKey(DepartmentService.requireText(contentFolderKey, "ContentFolderKey"));
        article.setLinkedAssessmentId(linkedAssessmentId);
        article.setPublicVisible(publicVisible);
        article.setBody(normalizeBody(body));
        Article savedArticle = articleRepository.save(article);
        ensureLinkedAssessmentAvailability(savedArticle);
        return savedArticle;
    }

    @Transactional
    public Article update(Integer articleId,
                          Integer skillId,
                          Integer skillMembershipId,
                          Integer courseVersionId,
                          int ordinal,
                          String title,
                          String description,
                          String contentFolderKey,
                          Integer linkedAssessmentId,
                          boolean publicVisible) {
        return update(articleId, skillId, skillMembershipId, courseVersionId, ordinal, title, description,
                contentFolderKey, linkedAssessmentId, publicVisible, null);
    }

    /**
     * @param body текст статьи в Markdown; null — оставить как есть (старые клиенты его не присылают),
     *             пустая строка — удалить текст
     */
    @Transactional
    public Article update(Integer articleId,
                          Integer skillId,
                          Integer skillMembershipId,
                          Integer courseVersionId,
                          int ordinal,
                          String title,
                          String description,
                          String contentFolderKey,
                          Integer linkedAssessmentId,
                          boolean publicVisible,
                          String body) {
        Article article = get(articleId);
        ArticlePlacement placement = resolvePlacement(skillId, skillMembershipId, courseVersionId);
        requireLinkedAssessment(linkedAssessmentId);
        int normalizedOrdinal = Math.max(1, ordinal);
        requireArticleOrdinalAvailable(
                placement.skillMembershipId(),
                placement.courseVersionId(),
                normalizedOrdinal,
                articleId
        );

        article.setSkillId(placement.skillId());
        article.setSkillMembershipId(placement.skillMembershipId());
        article.setCourseVersionId(placement.courseVersionId());
        article.setOrdinal(normalizedOrdinal);
        article.setTitle(DepartmentService.requireText(title, "Title"));
        article.setDescription(DepartmentService.trimToNull(description));
        article.setContentFolderKey(DepartmentService.requireText(contentFolderKey, "ContentFolderKey"));
        article.setLinkedAssessmentId(linkedAssessmentId);
        article.setPublicVisible(publicVisible);
        if (body != null) {
            article.setBody(normalizeBody(body));
        }
        ensureLinkedAssessmentAvailability(article);
        return article;
    }

    private static String normalizeBody(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        return body.replace("\r\n", "\n").strip();
    }

    @Transactional
    public Article updateLinkedAssessment(Integer articleId, Integer linkedAssessmentId) {
        Article article = get(articleId);
        requireLinkedAssessment(linkedAssessmentId);
        article.setLinkedAssessmentId(linkedAssessmentId);
        ensureLinkedAssessmentAvailability(article);
        return article;
    }

    /**
     * Удаляет статью вместе с тем, что принадлежит только ей: материалами (файлы стираются после коммита),
     * связями с ассессментами и их назначениями через статью, выдачами командам с прогрессом сотрудников и темами.
     * Вопросы в банке статьи, правила отбора вопросов в ассессментах и попытки сотрудников по ассессментам статьи
     * удалением статьи не трогаются: при их наличии удаление запрещено.
     */
    @Transactional
    public void delete(Integer id) {
        Article article = get(id);
        List<Topic> topics = topicRepository.findByCourseArticleIdOrderByOrdinalAsc(id);
        // Назначения со scope «статья» создаются автоматически при привязке ассессмента к статье.
        List<AssessmentAssignment> assessmentAssignments = assessmentAssignmentRepository.findByCourseArticleId(id);
        requireArticleDeletable(id, topics.stream().map(Topic::getId).toList(), assessmentAssignments);

        articleMaterialService.deleteAllForArticle(id);
        articleAssessmentLinkRepository.deleteByCourseArticleId(id);
        assessmentAssignmentRepository.deleteAll(assessmentAssignments);
        List<ArticleAssignment> assignments = articleAssignmentRepository.findByCourseArticleId(id);
        if (!assignments.isEmpty()) {
            employeeArticleProgressRepository.deleteByArticleAssignmentIdIn(
                    assignments.stream().map(ArticleAssignment::getId).toList()
            );
            articleAssignmentRepository.deleteAll(assignments);
        }
        topicRepository.deleteAll(topics);

        Long targetId = id.longValue();
        aiJobRepository.failQueuedByTypesAndTargetId(ARTICLE_AI_JOB_TYPES, targetId, "Статья удалена.", Instant.now());
        aiJobRepository.clearTargetId(ARTICLE_AI_JOB_TYPES, targetId);

        articleRepository.delete(article);
    }

    private void requireArticleDeletable(Integer articleId,
                                         List<Integer> topicIds,
                                         List<AssessmentAssignment> assessmentAssignments) {
        long questions = questionRepository.countByArticleOrTopics(articleId, topicIds);
        long selectionRules = selectionRuleRepository.countByArticleOrTopics(articleId, topicIds);
        long attempts = assessmentAssignments.isEmpty()
                ? 0
                : assessmentAttemptRepository.countByAssessmentAssignmentIdIn(
                        assessmentAssignments.stream().map(AssessmentAssignment::getId).toList()
                );

        List<String> reasons = new ArrayList<>();
        if (questions > 0) {
            reasons.add("в банке вопросов статьи и её тем есть вопросы (" + questions
                    + ") — перенесите их в тему другой статьи");
        }
        if (selectionRules > 0) {
            reasons.add("ассессменты отбирают вопросы из этой статьи или её тем (правил: " + selectionRules
                    + ") — измените правила отбора в ассессментах");
        }
        if (attempts > 0) {
            reasons.add("сотрудники уже проходили ассессменты, открытые через эту статью (попыток: " + attempts
                    + ") — результаты удаляются только вместе с ассессментом");
        }
        if (!reasons.isEmpty()) {
            throw new AuthConflictException("Нельзя удалить статью: " + String.join("; ", reasons) + ".");
        }
    }

    private ArticlePlacement resolvePlacement(Integer skillId,
                                             Integer skillMembershipId,
                                             Integer courseVersionId) {
        if (skillMembershipId != null) {
            SkillMembership membership = skillMembershipRepository.findById(skillMembershipId)
                    .orElseThrow(() -> new IllegalArgumentException("Skill membership not found: " + skillMembershipId));
            if (skillId != null && !skillId.equals(membership.getSkillId())) {
                throw new IllegalArgumentException("Skill membership " + skillMembershipId
                        + " does not belong to skill " + skillId + ".");
            }
            if (courseVersionId != null) {
                requireCourseVersionMatchesSkill(courseVersionId, membership.getSkillId());
            }
            return new ArticlePlacement(membership.getSkillId(), membership.getId(), courseVersionId);
        }

        if (courseVersionId == null) {
            throw new IllegalArgumentException("SkillMembershipId or CourseVersionId is required.");
        }
        Integer resolvedSkillId = courseVersionRepository.findSkillIdByCourseVersionId(courseVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + courseVersionId));
        if (skillId != null && !skillId.equals(resolvedSkillId)) {
            throw new IllegalArgumentException("Course version " + courseVersionId
                    + " does not belong to skill " + skillId + ".");
        }
        return new ArticlePlacement(resolvedSkillId, null, courseVersionId);
    }

    private void requireCourseVersionMatchesSkill(Integer courseVersionId, Integer skillId) {
        Integer courseVersionSkillId = courseVersionRepository.findSkillIdByCourseVersionId(courseVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + courseVersionId));
        if (!courseVersionSkillId.equals(skillId)) {
            throw new IllegalArgumentException(
                    "Course version " + courseVersionId + " does not belong to skill " + skillId + "."
            );
        }
    }

    private void requireArticleOrdinalAvailable(Integer skillMembershipId,
                                                Integer courseVersionId,
                                                int ordinal,
                                                Integer articleId) {
        if (skillMembershipId != null) {
            boolean exists = articleId == null
                    ? articleRepository.existsBySkillMembershipIdAndOrdinal(skillMembershipId, ordinal)
                    : articleRepository.existsBySkillMembershipIdAndOrdinalAndIdNot(skillMembershipId, ordinal, articleId);
            if (exists) {
                throw new AuthConflictException("Mentor article ordinal already exists: "
                        + skillMembershipId + "/" + ordinal);
            }
            return;
        }

        if (courseVersionId != null) {
            boolean exists = articleId == null
                    ? articleRepository.existsByCourseVersionIdAndOrdinal(courseVersionId, ordinal)
                    : articleRepository.existsByCourseVersionIdAndOrdinalAndIdNot(courseVersionId, ordinal, articleId);
            if (exists) {
                throw new AuthConflictException("Course article ordinal already exists: "
                        + courseVersionId + "/" + ordinal);
            }
        }
    }

    private void requireLinkedAssessment(Integer linkedAssessmentId) {
        if (linkedAssessmentId != null && !assessmentRepository.existsById(linkedAssessmentId)) {
            throw new IllegalArgumentException("Assessment not found: " + linkedAssessmentId);
        }
    }

    private void ensureLinkedAssessmentAvailability(Article article) {
        if (article.getLinkedAssessmentId() != null) {
            articleAssessmentLinkService.ensureArticleAssessmentAvailability(article.getId(), article.getLinkedAssessmentId());
        }
    }

    private record ArticlePlacement(Integer skillId, Integer skillMembershipId, Integer courseVersionId) {
    }
}
