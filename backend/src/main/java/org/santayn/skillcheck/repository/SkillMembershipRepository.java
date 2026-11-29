package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.skill.SkillMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SkillMembershipRepository extends JpaRepository<SkillMembership, Integer> {

    List<SkillMembership> findBySkillIdAndRemovedAtUtcIsNull(Integer skillId);

    List<SkillMembership> findByPersonIdAndRemovedAtUtcIsNull(Integer personId);

    boolean existsBySkillIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(Integer skillId, Integer personId, int role);

    @Query("""
            select membership
            from SkillMembership membership
            where (:skillId is null or membership.skillId = :skillId)
              and (:personId is null or membership.personId = :personId)
              and (:status is null or membership.status = :status)
              and (:activeOnly = false or membership.removedAtUtc is null)
            """)
    List<SkillMembership> findByFilters(@Param("skillId") Integer skillId,
                                          @Param("personId") Integer personId,
                                          @Param("status") Integer status,
                                          @Param("activeOnly") boolean activeOnly);
}
