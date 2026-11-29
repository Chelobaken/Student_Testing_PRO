package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.skill.DepartmentSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentSkillRepository extends JpaRepository<DepartmentSkill, Integer> {

    List<DepartmentSkill> findByDepartmentId(Integer departmentId);

    List<DepartmentSkill> findBySkillId(Integer skillId);

    Optional<DepartmentSkill> findByDepartmentIdAndSkillId(Integer departmentId, Integer skillId);

    boolean existsByDepartmentIdAndSkillId(Integer departmentId, Integer skillId);

    void deleteByDepartmentIdAndSkillId(Integer departmentId, Integer skillId);
}
