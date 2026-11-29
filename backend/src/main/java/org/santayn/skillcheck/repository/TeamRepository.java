package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.team.Team;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Integer> {

    Optional<Team> findByCode(String code);

    boolean existsByCode(String code);

    List<Team> findByDepartmentId(Integer departmentId);
}
