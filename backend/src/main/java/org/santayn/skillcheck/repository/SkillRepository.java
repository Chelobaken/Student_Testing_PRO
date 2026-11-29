package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.skill.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Integer> {

    Optional<Skill> findByName(String name);

    boolean existsByName(String name);
}
