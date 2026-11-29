package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.article.Article;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ArticleRepository extends JpaRepository<Article, Integer> {

    List<Article> findBySkillIdOrderByOrdinalAsc(Integer skillId);

    List<Article> findBySkillMembershipIdOrderByOrdinalAsc(Integer skillMembershipId);

    List<Article> findByCourseVersionIdOrderByOrdinalAsc(Integer courseVersionId);

    List<Article> findByLinkedAssessmentId(Integer linkedAssessmentId);

    boolean existsBySkillMembershipIdAndOrdinal(Integer skillMembershipId, int ordinal);

    boolean existsBySkillMembershipIdAndOrdinalAndIdNot(Integer skillMembershipId, int ordinal, Integer id);

    boolean existsByCourseVersionIdAndOrdinal(Integer courseVersionId, int ordinal);

    boolean existsByCourseVersionIdAndOrdinalAndIdNot(Integer courseVersionId, int ordinal, Integer id);

    @Query("""
            select coalesce(article.skillId, article.courseVersion.courseTemplate.skillId)
            from Article article
            where article.id = :courseArticleId
            """)
    Optional<Integer> findSkillIdByArticleId(@Param("courseArticleId") Integer courseArticleId);
}
