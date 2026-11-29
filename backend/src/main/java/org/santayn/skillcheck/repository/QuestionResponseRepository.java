package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.question.QuestionResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuestionResponseRepository extends JpaRepository<QuestionResponse, Long> {

    List<QuestionResponse> findByAssessmentAttemptId(Integer assessmentAttemptId);

    List<QuestionResponse> findByAssessmentAttemptIdIn(List<Integer> assessmentAttemptIds);

    List<QuestionResponse> findByAssessmentAttemptIdOrderByIdAsc(Integer assessmentAttemptId);

    Optional<QuestionResponse> findByAssessmentAttemptIdAndAssessmentQuestionId(Integer assessmentAttemptId, Long assessmentQuestionId);

    /** Ответы завершённых попыток в нужных состояниях проверки — для очереди «На проверку». */
    @Query("""
            select response
            from QuestionResponse response
            where response.reviewStatus in :statuses
              and response.assessmentAttempt.status = 2
              and response.assessmentAttempt.assessmentAssignment.assessmentId in :assessmentIds
            order by response.id desc
            """)
    List<QuestionResponse> findForReview(@Param("statuses") Collection<Integer> statuses,
                                         @Param("assessmentIds") Collection<Integer> assessmentIds,
                                         Pageable pageable);

    @Query("""
            select response.reviewStatus, count(response)
            from QuestionResponse response
            where response.reviewStatus in :statuses
              and response.assessmentAttempt.status = 2
              and response.assessmentAttempt.assessmentAssignment.assessmentId in :assessmentIds
            group by response.reviewStatus
            """)
    List<Object[]> countForReview(@Param("statuses") Collection<Integer> statuses,
                                  @Param("assessmentIds") Collection<Integer> assessmentIds);
}
