package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.team.TeamMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TeamMembershipRepository extends JpaRepository<TeamMembership, Integer> {

    List<TeamMembership> findByTeamIdAndRemovedAtUtcIsNull(Integer teamId);

    List<TeamMembership> findByPersonIdAndRemovedAtUtcIsNull(Integer personId);

    boolean existsByTeamIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(Integer teamId, Integer personId, int role);

    boolean existsByTeamIdAndRoleAndRemovedAtUtcIsNull(Integer teamId, int role);

    @Query("""
            select membership
            from TeamMembership membership
            where (:teamId is null or membership.teamId = :teamId)
              and (:personId is null or membership.personId = :personId)
              and (:status is null or membership.status = :status)
              and (:activeOnly = false or membership.removedAtUtc is null)
            """)
    List<TeamMembership> findByFilters(@Param("teamId") Integer teamId,
                                        @Param("personId") Integer personId,
                                        @Param("status") Integer status,
                                        @Param("activeOnly") boolean activeOnly);
}
