package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.department.Department;
import org.santayn.skillcheck.models.skill.DepartmentSkill;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.repository.DepartmentRepository;
import org.santayn.skillcheck.repository.DepartmentSkillRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DepartmentSkillService {

    private final DepartmentRepository departmentRepository;
    private final SkillRepository skillRepository;
    private final DepartmentSkillRepository departmentSkillRepository;
    private final MentoringAssignmentRepository mentoringAssignmentRepository;

    @Transactional(readOnly = true)
    public List<Skill> findSkillsByDepartment(Integer departmentId) {
        requireDepartment(departmentId);
        return departmentSkillRepository.findByDepartmentId(departmentId)
                .stream()
                .map(DepartmentSkill::getSkillId)
                .distinct()
                .map(this::requireSkill)
                .sorted(Comparator.comparing(Skill::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Department> findDepartmentsBySkill(Integer skillId) {
        requireSkill(skillId);
        return departmentSkillRepository.findBySkillId(skillId)
                .stream()
                .map(DepartmentSkill::getDepartmentId)
                .distinct()
                .map(this::requireDepartment)
                .sorted(Comparator.comparing(Department::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean exists(Integer departmentId, Integer skillId) {
        return departmentSkillRepository.existsByDepartmentIdAndSkillId(departmentId, skillId);
    }

    @Transactional
    public DepartmentSkill link(Integer departmentId, Integer skillId) {
        requireDepartment(departmentId);
        requireSkill(skillId);
        if (departmentSkillRepository.existsByDepartmentIdAndSkillId(departmentId, skillId)) {
            throw new AuthConflictException("Skill is already linked to department: " + departmentId + "/" + skillId);
        }

        DepartmentSkill departmentSkill = new DepartmentSkill();
        departmentSkill.setDepartmentId(departmentId);
        departmentSkill.setSkillId(skillId);
        return departmentSkillRepository.save(departmentSkill);
    }

    @Transactional
    public void unlink(Integer departmentId, Integer skillId) {
        requireDepartment(departmentId);
        requireSkill(skillId);
        if (!departmentSkillRepository.existsByDepartmentIdAndSkillId(departmentId, skillId)) {
            throw new IllegalArgumentException("Department skill link not found: " + departmentId + "/" + skillId);
        }
        if (mentoringAssignmentRepository.existsByDepartmentIdAndSkillId(departmentId, skillId)) {
            throw new IllegalArgumentException(
                    "Cannot unlink skill from department while mentoring assignments exist: " + departmentId + "/" + skillId
            );
        }
        departmentSkillRepository.deleteByDepartmentIdAndSkillId(departmentId, skillId);
    }

    private Department requireDepartment(Integer departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new IllegalArgumentException("Department not found: " + departmentId));
    }

    private Skill requireSkill(Integer skillId) {
        return skillRepository.findById(skillId)
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: " + skillId));
    }
}
