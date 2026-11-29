package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MentoringAssignmentRepository extends JpaRepository<MentoringAssignment, Integer> {

    List<MentoringAssignment> findByTeamId(Integer teamId);

    List<MentoringAssignment> findBySkillMembershipId(Integer skillMembershipId);

    @Query("""
            select count(assignment) > 0
            from MentoringAssignment assignment
            where assignment.skillMembership.skillId = :skillId
              and assignment.teamId = :teamId
              and assignment.level = :level
              and assignment.planYear = :planYear
              and assignment.period = :period
            """)
    boolean existsBySkillIdAndTeamIdAndLevelAndPlanYearAndPeriod(@Param("skillId") Integer skillId,
                                                                                 @Param("teamId") Integer teamId,
                                                                                 @Param("level") Integer level,
                                                                                 @Param("planYear") int planYear,
                                                                                 @Param("period") int period);

    @Query("""
            select count(assignment) > 0
            from MentoringAssignment assignment
            where assignment.skillMembership.skillId = :skillId
              and assignment.teamId = :teamId
              and assignment.level = :level
              and assignment.planYear = :planYear
              and assignment.period = :period
              and assignment.id <> :assignmentId
            """)
    boolean existsBySkillIdAndTeamIdAndLevelAndPlanYearAndPeriodAndIdNot(@Param("skillId") Integer skillId,
                                                                                         @Param("teamId") Integer teamId,
                                                                                         @Param("level") Integer level,
                                                                                         @Param("planYear") int planYear,
                                                                                         @Param("period") int period,
                                                                                         @Param("assignmentId") Integer assignmentId);

    @Query("""
            select assignment
            from MentoringAssignment assignment
            where (:teamId is null or assignment.teamId = :teamId)
              and (:skillMembershipId is null or assignment.skillMembershipId = :skillMembershipId)
              and (:courseVersionId is null or assignment.courseVersionId = :courseVersionId)
              and (:departmentId is null or assignment.team.departmentId = :departmentId)
              and (:loadTypeId is null or assignment.loadTypeId = :loadTypeId)
              and (:level is null or assignment.level = :level)
              and (:period is null or assignment.period = :period)
              and (:planYear is null or assignment.planYear = :planYear)
              and (:status is null or assignment.status = :status)
            """)
    List<MentoringAssignment> findByFilters(@Param("teamId") Integer teamId,
                                           @Param("skillMembershipId") Integer skillMembershipId,
                                           @Param("courseVersionId") Integer courseVersionId,
                                           @Param("departmentId") Integer departmentId,
                                           @Param("loadTypeId") Integer loadTypeId,
                                           @Param("level") Integer level,
                                           @Param("period") Integer period,
                                           @Param("planYear") Integer planYear,
                                           @Param("status") Integer status);

    @Query("""
            select count(assignment) > 0
            from MentoringAssignment assignment
            where assignment.team.departmentId = :departmentId
              and assignment.skillMembership.skillId = :skillId
            """)
    boolean existsByDepartmentIdAndSkillId(@Param("departmentId") Integer departmentId,
                                          @Param("skillId") Integer skillId);
}
