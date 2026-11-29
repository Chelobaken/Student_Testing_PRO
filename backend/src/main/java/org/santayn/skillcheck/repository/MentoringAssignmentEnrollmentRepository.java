package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MentoringAssignmentEnrollmentRepository extends JpaRepository<MentoringAssignmentEnrollment, Integer> {

    List<MentoringAssignmentEnrollment> findByMentoringAssignmentId(Integer mentoringAssignmentId);

    List<MentoringAssignmentEnrollment> findByTeamMembershipId(Integer teamMembershipId);

    @Query("""
            select enrollment
            from MentoringAssignmentEnrollment enrollment
            where (:mentoringAssignmentId is null or enrollment.mentoringAssignmentId = :mentoringAssignmentId)
              and (:teamMembershipId is null or enrollment.teamMembershipId = :teamMembershipId)
              and (:teamId is null or enrollment.teamId = :teamId)
              and (:status is null or enrollment.status = :status)
            """)
    List<MentoringAssignmentEnrollment> findByFilters(@Param("mentoringAssignmentId") Integer mentoringAssignmentId,
                                                     @Param("teamMembershipId") Integer teamMembershipId,
                                                     @Param("teamId") Integer teamId,
                                                     @Param("status") Integer status);
}
