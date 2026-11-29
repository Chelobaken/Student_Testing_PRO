package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.department.DepartmentMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DepartmentMembershipRepository extends JpaRepository<DepartmentMembership, Integer> {

    List<DepartmentMembership> findByDepartmentIdAndRemovedAtUtcIsNull(Integer departmentId);

    List<DepartmentMembership> findByPersonIdAndRemovedAtUtcIsNull(Integer personId);

    boolean existsByDepartmentIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(Integer departmentId, Integer personId, int role);

    @Query("""
            select membership
            from DepartmentMembership membership
            where (:departmentId is null or membership.departmentId = :departmentId)
              and (:personId is null or membership.personId = :personId)
              and (:status is null or membership.status = :status)
              and (:activeOnly = false or membership.removedAtUtc is null)
            """)
    List<DepartmentMembership> findByFilters(@Param("departmentId") Integer departmentId,
                                          @Param("personId") Integer personId,
                                          @Param("status") Integer status,
                                          @Param("activeOnly") boolean activeOnly);
}
