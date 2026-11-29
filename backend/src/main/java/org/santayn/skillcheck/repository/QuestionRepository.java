package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.question.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByAssessmentIdOrderByOrdinalAsc(Integer assessmentId);

    void deleteByAssessmentId(Integer assessmentId);

    List<Question> findByTopicIdAndAssessmentIdIsNullOrderByOrdinalAsc(Integer topicId);

    List<Question> findByAssessmentIdAndActiveTrueOrderByOrdinalAsc(Integer assessmentId);

    List<Question> findByTopicIdAndAssessmentIdIsNullAndActiveTrueOrderByOrdinalAsc(Integer topicId);

    List<Question> findByAssessmentIdAndCourseArticleIdAndActiveTrueOrderByOrdinalAsc(Integer assessmentId, Integer courseArticleId);

    List<Question> findByAssessmentIdAndCourseArticleIdAndTypeAndActiveTrueOrderByOrdinalAsc(Integer assessmentId, Integer courseArticleId, int type);

    List<Question> findByAssessmentIdAndTopicIdAndActiveTrueOrderByOrdinalAsc(Integer assessmentId, Integer topicId);

    List<Question> findByAssessmentIdAndTopicIdAndTypeAndActiveTrueOrderByOrdinalAsc(Integer assessmentId, Integer topicId, int type);

    List<Question> findByTopicIdAndAssessmentIdIsNullAndTypeAndActiveTrueOrderByOrdinalAsc(Integer topicId, int type);

    boolean existsByAssessmentIdAndOrdinal(Integer assessmentId, int ordinal);

    boolean existsByAssessmentIdAndOrdinalAndIdNot(Integer assessmentId, int ordinal, Long id);

    boolean existsByTopicIdAndAssessmentIdIsNullAndOrdinal(Integer topicId, int ordinal);

    boolean existsByTopicIdAndAssessmentIdIsNullAndOrdinalAndIdNot(Integer topicId, int ordinal, Long id);

    long countByAssessmentId(Integer assessmentId);

    long countByTopicIdAndAssessmentIdIsNull(Integer topicId);

    @Query("select coalesce(max(q.ordinal), 0) from Question q where q.assessmentId = :assessmentId")
    int findMaxOrdinalByAssessmentId(@Param("assessmentId") Integer assessmentId);

    @Query("select coalesce(max(q.ordinal), 0) from Question q where q.topicId = :topicId and q.assessmentId is null")
    int findMaxOrdinalByTopicId(@Param("topicId") Integer topicId);

    @Query("select count(item) from Question item where item.courseArticleId = :articleId or item.topicId in :topicIds")
    long countByArticleOrTopics(@Param("articleId") Integer articleId, @Param("topicIds") Collection<Integer> topicIds);
}
