package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.department.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Integer> {

    Optional<Department> findByCode(String code);

    boolean existsByCode(String code);

    @Query("""
            select department
            from Department department
            where exists (
                select 1
                from DepartmentSkill departmentSkill
                where departmentSkill.departmentId = department.id
                  and departmentSkill.skillId = :skillId
            )
            """)
    List<Department> findBySkillId(@Param("skillId") Integer skillId);
}
