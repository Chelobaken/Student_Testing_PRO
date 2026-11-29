package org.santayn.skillcheck.service;

import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ассессменты, результаты которых видит наставник: свои ассессменты и ассессменты, привязанные к его статьям
 * (статьи навыков, за которыми он закреплён, и статьи его шаблонов курсов).
 */
@Service
public class MentorAssessmentScopeService {

    private static final int SKILL_ROLE_MENTOR = 1;

    private final AssessmentRepository assessmentRepository;
    private final SkillMembershipRepository skillMembershipRepository;
    private final ArticleRepository articleRepository;
    private final CourseTemplateRepository courseTemplateRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final AssessmentAssignmentRepository assessmentAssignmentRepository;
    private final ArticleAssessmentLinkService articleAssessmentLinkService;

    public MentorAssessmentScopeService(AssessmentRepository assessmentRepository,
                                   SkillMembershipRepository skillMembershipRepository,
                                   ArticleRepository articleRepository,
                                   CourseTemplateRepository courseTemplateRepository,
                                   CourseVersionRepository courseVersionRepository,
                                   AssessmentAssignmentRepository assessmentAssignmentRepository,
                                   ArticleAssessmentLinkService articleAssessmentLinkService) {
        this.assessmentRepository = assessmentRepository;
        this.skillMembershipRepository = skillMembershipRepository;
        this.articleRepository = articleRepository;
        this.courseTemplateRepository = courseTemplateRepository;
        this.courseVersionRepository = courseVersionRepository;
        this.assessmentAssignmentRepository = assessmentAssignmentRepository;
        this.articleAssessmentLinkService = articleAssessmentLinkService;
    }

    @Transactional(readOnly = true)
    public Set<Integer> allAssessmentIds() {
        return assessmentRepository.findAll().stream()
                .map(Assessment::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Transactional(readOnly = true)
    public Set<Integer> mentorAssessmentIds(Integer mentorPersonId) {
        Set<Integer> ids = assessmentRepository.findAll().stream()
                .filter(assessment -> mentorPersonId.equals(assessment.getAuthorPersonId()))
                .map(Assessment::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (Article article : mentorArticles(mentorPersonId).values()) {
            ids.addAll(articleAssessmentLinkService.findAssessmentIdsByArticleId(article.getId()));
            assessmentAssignmentRepository.findByCourseArticleId(article.getId())
                    .stream()
                    .map(AssessmentAssignment::getAssessmentId)
                    .forEach(ids::add);
            if (article.getLinkedAssessmentId() != null) {
                ids.add(article.getLinkedAssessmentId());
            }
        }
        return ids;
    }

    private Map<Integer, Article> mentorArticles(Integer mentorPersonId) {
        Map<Integer, Article> articlesById = new LinkedHashMap<>();
        for (SkillMembership membership : skillMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(mentorPersonId)) {
            if (membership.getRole() != SKILL_ROLE_MENTOR) {
                continue;
            }
            articleRepository.findBySkillMembershipIdOrderByOrdinalAsc(membership.getId())
                    .forEach(article -> articlesById.put(article.getId(), article));
            for (CourseTemplate template : courseTemplateRepository.findByFilters(
                    membership.getSkillId(), mentorPersonId, false)) {
                for (CourseVersion version : courseVersionRepository.findByCourseTemplateIdOrderByVersionNumberDesc(template.getId())) {
                    articleRepository.findByCourseVersionIdOrderByOrdinalAsc(version.getId())
                            .forEach(article -> articlesById.putIfAbsent(article.getId(), article));
                }
            }
        }
        return articlesById;
    }
}
