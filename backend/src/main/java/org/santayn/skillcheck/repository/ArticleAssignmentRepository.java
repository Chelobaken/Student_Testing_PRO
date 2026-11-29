package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.article.ArticleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ArticleAssignmentRepository extends JpaRepository<ArticleAssignment, Integer> {

    List<ArticleAssignment> findByMentoringAssignmentId(Integer mentoringAssignmentId);

    List<ArticleAssignment> findByCourseArticleId(Integer courseArticleId);

    Optional<ArticleAssignment> findByMentoringAssignmentIdAndCourseArticleId(Integer mentoringAssignmentId, Integer courseArticleId);
}
