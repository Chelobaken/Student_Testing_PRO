package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.department.DepartmentMembership;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.repository.DepartmentMembershipRepository;
import org.santayn.skillcheck.repository.DepartmentRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MembershipService {

    private final PersonRepository personRepository;
    private final DepartmentRepository departmentRepository;
    private final TeamRepository teamRepository;
    private final SkillRepository skillRepository;
    private final DepartmentMembershipRepository departmentMembershipRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final SkillMembershipRepository skillMembershipRepository;

    @Transactional(readOnly = true)
    public List<DepartmentMembership> departmentMembers(Integer departmentId, Integer personId, Integer status, boolean activeOnly) {
        return departmentMembershipRepository.findByFilters(departmentId, personId, status, activeOnly);
    }

    @Transactional(readOnly = true)
    public DepartmentMembership getDepartmentMembership(Integer membershipId) {
        return departmentMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new IllegalArgumentException("Department membership not found: " + membershipId));
    }

    @Transactional
    public DepartmentMembership addDepartmentMember(Integer departmentId, Integer personId, int role, String notes) {
        requirePerson(personId);
        if (!departmentRepository.existsById(departmentId)) {
            throw new IllegalArgumentException("Department not found: " + departmentId);
        }
        requireRole(role);
        if (departmentMembershipRepository.existsByDepartmentIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(departmentId, personId, role)) {
            throw new AuthConflictException("Active department membership already exists for this department, person and role.");
        }

        DepartmentMembership membership = new DepartmentMembership();
        membership.setDepartmentId(departmentId);
        membership.setPersonId(personId);
        membership.setRole(role);
        membership.setStatus(1);
        membership.setAssignedAtUtc(Instant.now());
        membership.setNotes(DepartmentService.trimToNull(notes));
        return departmentMembershipRepository.save(membership);
    }

    @Transactional(readOnly = true)
    public List<TeamMembership> teamMembers(Integer teamId, Integer personId, Integer status, boolean activeOnly) {
        return teamMembershipRepository.findByFilters(teamId, personId, status, activeOnly);
    }

    @Transactional(readOnly = true)
    public TeamMembership getTeamMembership(Integer membershipId) {
        return teamMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new IllegalArgumentException("Team membership not found: " + membershipId));
    }

    @Transactional
    public TeamMembership addTeamMember(Integer teamId, Integer personId, int role, String notes) {
        requirePerson(personId);
        if (!teamRepository.existsById(teamId)) {
            throw new IllegalArgumentException("Team not found: " + teamId);
        }
        requireRole(role);
        if (teamMembershipRepository.existsByTeamIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(teamId, personId, role)) {
            throw new AuthConflictException("Active team membership already exists for this team, person and role.");
        }
        if (role == 2 && teamMembershipRepository.existsByTeamIdAndRoleAndRemovedAtUtcIsNull(teamId, role)) {
            throw new AuthConflictException("Active team curator already exists for this team.");
        }

        TeamMembership membership = new TeamMembership();
        membership.setTeamId(teamId);
        membership.setPersonId(personId);
        membership.setRole(role);
        membership.setStatus(1);
        membership.setAssignedAtUtc(Instant.now());
        membership.setNotes(DepartmentService.trimToNull(notes));
        return teamMembershipRepository.save(membership);
    }

    @Transactional(readOnly = true)
    public List<SkillMembership> skillMembers(Integer skillId, Integer personId, Integer status, boolean activeOnly) {
        return skillMembershipRepository.findByFilters(skillId, personId, status, activeOnly);
    }

    @Transactional(readOnly = true)
    public SkillMembership getSkillMembership(Integer membershipId) {
        return skillMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new IllegalArgumentException("Skill membership not found: " + membershipId));
    }

    @Transactional
    public SkillMembership addSkillMember(Integer skillId, Integer personId, int role, String notes) {
        requirePerson(personId);
        if (!skillRepository.existsById(skillId)) {
            throw new IllegalArgumentException("Skill not found: " + skillId);
        }
        requireRole(role);
        if (skillMembershipRepository.existsBySkillIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(skillId, personId, role)) {
            throw new AuthConflictException("Active skill membership already exists for this skill, person and role.");
        }

        SkillMembership membership = new SkillMembership();
        membership.setSkillId(skillId);
        membership.setPersonId(personId);
        membership.setRole(role);
        membership.setStatus(1);
        membership.setAssignedAtUtc(Instant.now());
        membership.setNotes(DepartmentService.trimToNull(notes));
        return skillMembershipRepository.save(membership);
    }

    @Transactional
    public DepartmentMembership updateDepartmentMembershipStatus(Integer membershipId, int status) {
        DepartmentMembership membership = getDepartmentMembership(membershipId);
        applyMembershipStatus(membership, status);
        return membership;
    }

    @Transactional
    public DepartmentMembership updateDepartmentMembership(Integer membershipId, int status, String notes) {
        DepartmentMembership membership = getDepartmentMembership(membershipId);
        applyMembershipStatus(membership, status);
        membership.setNotes(DepartmentService.trimToNull(notes));
        return membership;
    }

    @Transactional
    public TeamMembership updateTeamMembershipStatus(Integer membershipId, int status) {
        TeamMembership membership = getTeamMembership(membershipId);
        applyMembershipStatus(membership, status);
        return membership;
    }

    @Transactional
    public TeamMembership updateTeamMembership(Integer membershipId, int status, String notes) {
        TeamMembership membership = getTeamMembership(membershipId);
        applyMembershipStatus(membership, status);
        membership.setNotes(DepartmentService.trimToNull(notes));
        return membership;
    }

    @Transactional
    public SkillMembership updateSkillMembershipStatus(Integer membershipId, int status) {
        SkillMembership membership = getSkillMembership(membershipId);
        applyMembershipStatus(membership, status);
        return membership;
    }

    @Transactional
    public SkillMembership updateSkillMembership(Integer membershipId, int status, String notes) {
        SkillMembership membership = getSkillMembership(membershipId);
        applyMembershipStatus(membership, status);
        membership.setNotes(DepartmentService.trimToNull(notes));
        return membership;
    }

    private void requirePerson(Integer personId) {
        if (!personRepository.existsById(personId)) {
            throw new IllegalArgumentException("Person not found: " + personId);
        }
    }

    private static void requireRole(int role) {
        if (role < 1 || role > 4) {
            throw new IllegalArgumentException("Role must be between 1 and 4.");
        }
    }

    private static void requireStatus(int status) {
        if (status < 1 || status > 3) {
            throw new IllegalArgumentException("Status must be between 1 and 3.");
        }
    }

    private static void applyMembershipStatus(DepartmentMembership membership, int status) {
        requireStatus(status);
        membership.setStatus(status);
        membership.setRemovedAtUtc(status == 3 ? Instant.now() : null);
    }

    private static void applyMembershipStatus(TeamMembership membership, int status) {
        requireStatus(status);
        membership.setStatus(status);
        membership.setRemovedAtUtc(status == 3 ? Instant.now() : null);
    }

    private static void applyMembershipStatus(SkillMembership membership, int status) {
        requireStatus(status);
        membership.setStatus(status);
        membership.setRemovedAtUtc(status == 3 ? Instant.now() : null);
    }
}
