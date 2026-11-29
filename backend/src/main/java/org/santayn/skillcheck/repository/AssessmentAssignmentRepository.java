package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface AssessmentAssignmentRepository extends JpaRepository<AssessmentAssignment, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select assignment from AssessmentAssignment assignment where assignment.id = :id")
    Optional<AssessmentAssignment> findByIdForUpdate(@Param("id") Integer id);

    List<AssessmentAssignment> findByAssessmentId(Integer assessmentId);

    void deleteByAssessmentId(Integer assessmentId);

    List<AssessmentAssignment> findByCourseVersionId(Integer courseVersionId);

    List<AssessmentAssignment> findByCourseArticleId(Integer courseArticleId);

    List<AssessmentAssignment> findByMentoringAssignmentId(Integer mentoringAssignmentId);

    Optional<AssessmentAssignment> findFirstByAssessmentIdAndCourseArticleId(Integer assessmentId, Integer courseArticleId);

    @Query("""
            select assignment
            from AssessmentAssignment assignment
            where assignment.assessmentId = :assessmentId
              and assignment.mentoringAssignmentId in :mentoringAssignmentIds
            """)
    List<AssessmentAssignment> findByAssessmentIdAndMentoringAssignmentIdIn(@Param("assessmentId") Integer assessmentId,
                                                               @Param("mentoringAssignmentIds") List<Integer> mentoringAssignmentIds);

    boolean existsByAssessmentIdAndScope(Integer assessmentId, int scope);

    boolean existsByAssessmentIdAndCourseVersionId(Integer assessmentId, Integer courseVersionId);

    boolean existsByAssessmentIdAndCourseArticleId(Integer assessmentId, Integer courseArticleId);

    boolean existsByAssessmentIdAndMentoringAssignmentId(Integer assessmentId, Integer mentoringAssignmentId);

    boolean existsByAssessmentIdAndScopeAndIdNot(Integer assessmentId, int scope, Integer id);

    boolean existsByAssessmentIdAndCourseVersionIdAndIdNot(Integer assessmentId, Integer courseVersionId, Integer id);

    boolean existsByAssessmentIdAndCourseArticleIdAndIdNot(Integer assessmentId, Integer courseArticleId, Integer id);

    boolean existsByAssessmentIdAndMentoringAssignmentIdAndIdNot(Integer assessmentId, Integer mentoringAssignmentId, Integer id);
}
