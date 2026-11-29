package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleAssessmentLink;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.ArticleAssessmentLinkRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ArticleAssessmentLinkService {

    private final ArticleRepository articleRepository;
    private final ArticleAssessmentLinkRepository articleAssessmentLinkRepository;
    private final AssessmentAssignmentRepository assessmentAssignmentRepository;
    private final AssessmentRepository assessmentRepository;

    @Transactional(readOnly = true)
    public List<Assessment> findAssessmentsByArticleId(Integer articleId) {
        requireArticle(articleId);
        return articleAssessmentLinkRepository.findByCourseArticleIdOrderByIdAsc(articleId)
                .stream()
                .map(ArticleAssessmentLink::getAssessmentId)
                .map(assessmentRepository::findById)
                .flatMap(Optional::stream)
                .toList();
    }

    @Transactional(readOnly = true)
    public Set<Integer> findAssessmentIdsByArticleId(Integer articleId) {
        requireArticle(articleId);
        return articleAssessmentLinkRepository.findByCourseArticleIdOrderByIdAsc(articleId)
                .stream()
                .map(ArticleAssessmentLink::getAssessmentId)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);
    }

    @Transactional
    public List<Assessment> replaceArticleAssessments(Integer articleId, List<Integer> assessmentIds) {
        Article article = requireArticle(articleId);
        Integer skillId = article.getSkillId() != null
                ? article.getSkillId()
                : articleRepository.findSkillIdByArticleId(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article skill not found: " + articleId));

        LinkedHashSet<Integer> selectedIds = (assessmentIds == null ? List.<Integer>of() : assessmentIds)
                .stream()
                .filter(id -> id != null && id > 0)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);

        for (Integer assessmentId : selectedIds) {
            if (!assessmentRepository.existsById(assessmentId)) {
                throw new IllegalArgumentException("Assessment not found: " + assessmentId);
            }
            if (!assessmentRepository.existsInSkill(assessmentId, skillId)) {
                throw new IllegalArgumentException("Assessment " + assessmentId + " does not belong to skill " + skillId + ".");
            }
        }

        List<ArticleAssessmentLink> existingLinks = articleAssessmentLinkRepository.findByCourseArticleIdOrderByIdAsc(articleId);
        LinkedHashMap<Integer, ArticleAssessmentLink> existingByAssessmentId = new LinkedHashMap<>();
        existingLinks.forEach(link -> existingByAssessmentId.put(link.getAssessmentId(), link));

        existingLinks.stream()
                .filter(link -> !selectedIds.contains(link.getAssessmentId()))
                .forEach(articleAssessmentLinkRepository::delete);

        selectedIds.stream()
                .filter(assessmentId -> !existingByAssessmentId.containsKey(assessmentId))
                .forEach(assessmentId -> {
                    ArticleAssessmentLink link = new ArticleAssessmentLink();
                    link.setCourseArticleId(articleId);
                    link.setAssessmentId(assessmentId);
                    articleAssessmentLinkRepository.save(link);
                });

        selectedIds.forEach(assessmentId -> ensureArticleAssessmentAvailability(articleId, assessmentId));

        return findAssessmentsByArticleId(articleId);
    }

    @Transactional
    public AssessmentAssignment ensureArticleAssessmentAvailability(Integer articleId, Integer assessmentId) {
        requireArticle(articleId);
        if (!assessmentRepository.existsById(assessmentId)) {
            throw new IllegalArgumentException("Assessment not found: " + assessmentId);
        }

        Instant now = Instant.now();
        Instant defaultAvailableFrom = now.minus(1, ChronoUnit.MINUTES);
        Instant defaultAvailableUntil = now.plus(3650, ChronoUnit.DAYS);

        AssessmentAssignment assignment = assessmentAssignmentRepository
                .findFirstByAssessmentIdAndCourseArticleId(assessmentId, articleId)
                .orElseGet(() -> {
                    AssessmentAssignment created = new AssessmentAssignment();
                    created.setAssessmentId(assessmentId);
                    created.setScope(3);
                    created.setCourseArticleId(articleId);
                    created.setAvailableFromUtc(defaultAvailableFrom);
                    created.setAvailableUntilUtc(defaultAvailableUntil);
                    created.setStatus(2);
                    return created;
                });

        boolean changed = assignment.getId() == null;
        if (assignment.getScope() != 3) {
            assignment.setScope(3);
            changed = true;
        }
        if (!Objects.equals(assignment.getCourseArticleId(), articleId)) {
            assignment.setCourseArticleId(articleId);
            changed = true;
        }
        if (assignment.getCourseVersionId() != null) {
            assignment.setCourseVersionId(null);
            changed = true;
        }
        if (assignment.getMentoringAssignmentId() != null) {
            assignment.setMentoringAssignmentId(null);
            changed = true;
        }
        if (assignment.getAvailableFromUtc() == null || now.isBefore(assignment.getAvailableFromUtc())) {
            assignment.setAvailableFromUtc(defaultAvailableFrom);
            changed = true;
        }
        if (assignment.getAvailableUntilUtc() == null || !now.isBefore(assignment.getAvailableUntilUtc())) {
            assignment.setAvailableUntilUtc(defaultAvailableUntil);
            changed = true;
        }
        if (assignment.getStatus() != 2) {
            assignment.setStatus(2);
            changed = true;
        }

        return changed ? assessmentAssignmentRepository.save(assignment) : assignment;
    }

    private Article requireArticle(Integer articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));
    }
}
