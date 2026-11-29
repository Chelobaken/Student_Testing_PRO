package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.repository.DepartmentRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class TeamService {

    private final TeamRepository teamRepository;
    private final DepartmentRepository departmentRepository;

    @Transactional(readOnly = true)
    public List<Team> findAll(Integer departmentId) {
        return departmentId == null ? teamRepository.findAll() : teamRepository.findByDepartmentId(departmentId);
    }

    @Transactional(readOnly = true)
    public Team get(Integer id) {
        return teamRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Team not found: " + id));
    }

    @Transactional
    public Team create(String name, String code, Integer departmentId) {
        String normalizedCode = DepartmentService.requireText(code, "Code").toLowerCase(Locale.ROOT);
        if (teamRepository.existsByCode(normalizedCode)) {
            throw new AuthConflictException("Team code already exists: " + normalizedCode);
        }
        if (!departmentRepository.existsById(departmentId)) {
            throw new IllegalArgumentException("Department not found: " + departmentId);
        }

        Team team = new Team();
        team.setName(DepartmentService.requireText(name, "Name"));
        team.setCode(normalizedCode);
        team.setDepartmentId(departmentId);
        return teamRepository.save(team);
    }

    @Transactional
    public Team update(Integer id, String name, String code, Integer departmentId) {
        Team team = get(id);
        if (name != null) {
            team.setName(DepartmentService.requireText(name, "Name"));
        }
        if (code != null) {
            String normalizedCode = DepartmentService.requireText(code, "Code").toLowerCase(Locale.ROOT);
            if (!normalizedCode.equals(team.getCode()) && teamRepository.existsByCode(normalizedCode)) {
                throw new AuthConflictException("Team code already exists: " + normalizedCode);
            }
            team.setCode(normalizedCode);
        }
        if (departmentId != null) {
            if (!departmentRepository.existsById(departmentId)) {
                throw new IllegalArgumentException("Department not found: " + departmentId);
            }
            team.setDepartmentId(departmentId);
        }
        return team;
    }

    @Transactional
    public void delete(Integer id) {
        Team team = get(id);
        teamRepository.delete(team);
    }
}
