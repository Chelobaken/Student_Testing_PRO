package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.article.ArticleAssessmentLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ArticleAssessmentLinkRepository extends JpaRepository<ArticleAssessmentLink, Integer> {

    List<ArticleAssessmentLink> findByCourseArticleIdOrderByIdAsc(Integer courseArticleId);

    void deleteByAssessmentId(Integer assessmentId);

    boolean existsByCourseArticleIdAndAssessmentId(Integer courseArticleId, Integer assessmentId);

    void deleteByCourseArticleId(Integer courseArticleId);
}
