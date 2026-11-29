package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Integer> {

    List<AssessmentAttempt> findByPersonId(Integer personId);

    List<AssessmentAttempt> findByAssessmentAssignmentId(Integer assessmentAssignmentId);

    List<AssessmentAttempt> findByAssessmentAssignmentIdIn(List<Integer> assessmentAssignmentIds);

    void deleteByAssessmentAssignmentIdIn(List<Integer> assessmentAssignmentIds);

    List<AssessmentAttempt> findByAssessmentAssignmentIdAndPersonId(Integer assessmentAssignmentId, Integer personId);

    long countByAssessmentAssignmentIdAndPersonId(Integer assessmentAssignmentId, Integer personId);

    long countByAssessmentAssignmentIdIn(Collection<Integer> assessmentAssignmentIds);

    @Query("""
            select attempt
            from AssessmentAttempt attempt
            where attempt.assessmentAssignment.assessmentId = :assessmentId
              and attempt.personId = :personId
            """)
    List<AssessmentAttempt> findByAssessmentIdAndPersonId(@Param("assessmentId") Integer assessmentId,
                                              @Param("personId") Integer personId);

    @Query("""
            select count(attempt)
            from AssessmentAttempt attempt
            where attempt.assessmentAssignment.assessmentId = :assessmentId
              and attempt.personId = :personId
            """)
    long countByAssessmentIdAndPersonId(@Param("assessmentId") Integer assessmentId,
                                  @Param("personId") Integer personId);
}
