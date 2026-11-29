package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.assessment.AssessmentQuestionSelectionRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface AssessmentQuestionSelectionRuleRepository extends JpaRepository<AssessmentQuestionSelectionRule, Long> {

    List<AssessmentQuestionSelectionRule> findByAssessmentIdOrderByOrdinalAsc(Integer assessmentId);

    void deleteByAssessmentId(Integer assessmentId);

    boolean existsByAssessmentIdAndCourseArticleId(Integer assessmentId, Integer courseArticleId);

    @Query("select count(item) from AssessmentQuestionSelectionRule item where item.courseArticleId = :articleId or item.topicId in :topicIds")
    long countByArticleOrTopics(@Param("articleId") Integer articleId, @Param("topicIds") Collection<Integer> topicIds);
}
