package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.skill.SkillMembershipLoadType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillMembershipLoadTypeRepository extends JpaRepository<SkillMembershipLoadType, Integer> {

    List<SkillMembershipLoadType> findBySkillMembershipIdAndRemovedAtUtcIsNull(Integer skillMembershipId);

    List<SkillMembershipLoadType> findByMentoringLoadTypeIdAndRemovedAtUtcIsNull(Integer mentoringLoadTypeId);

    Optional<SkillMembershipLoadType> findBySkillMembershipIdAndMentoringLoadTypeIdAndRemovedAtUtcIsNull(
            Integer skillMembershipId,
            Integer mentoringLoadTypeId
    );
}
