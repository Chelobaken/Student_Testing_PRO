package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.mentor.MentoringLoadType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MentoringLoadTypeRepository extends JpaRepository<MentoringLoadType, Integer> {

    Optional<MentoringLoadType> findByName(String name);

    boolean existsByNameAndIdNot(String name, Integer id);
}
