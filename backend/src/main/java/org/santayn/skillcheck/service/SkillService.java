package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.repository.SkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SkillService {

    private final SkillRepository skillRepository;

    @Transactional(readOnly = true)
    public List<Skill> findAll() {
        return skillRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Skill get(Integer id) {
        return skillRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: " + id));
    }

    @Transactional
    public Skill create(String name, String description) {
        String normalizedName = DepartmentService.requireText(name, "Name");
        if (skillRepository.existsByName(normalizedName)) {
            throw new AuthConflictException("Skill already exists: " + normalizedName);
        }

        Skill skill = new Skill();
        skill.setName(normalizedName);
        skill.setDescription(DepartmentService.trimToNull(description));
        return skillRepository.save(skill);
    }

    @Transactional
    public Skill update(Integer id, String name, String description) {
        Skill skill = get(id);
        if (name != null) {
            String normalizedName = DepartmentService.requireText(name, "Name");
            if (!normalizedName.equals(skill.getName()) && skillRepository.existsByName(normalizedName)) {
                throw new AuthConflictException("Skill already exists: " + normalizedName);
            }
            skill.setName(normalizedName);
        }
        skill.setDescription(DepartmentService.trimToNull(description));
        return skill;
    }

    @Transactional
    public void delete(Integer id) {
        Skill skill = get(id);
        skillRepository.delete(skill);
    }
}
