package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.MembershipService;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/memberships")
public class MembershipRestController {

    private final MembershipService membershipService;
    private final CurrentUserAccessService accessService;

    public MembershipRestController(MembershipService membershipService, CurrentUserAccessService accessService) {
        this.membershipService = membershipService;
        this.accessService = accessService;
    }

    @GetMapping("/departments")
    public List<ApiResponses.DepartmentMembershipResponse> departmentMembers(@RequestParam(required = false) Integer departmentId,
                                                                       @RequestParam(required = false) Integer personId,
                                                                       @RequestParam(required = false) Integer status,
                                                                       @RequestParam(defaultValue = "true") boolean activeOnly,
                                                                       Authentication authentication) {
        return ApiResponses.list(membershipService.departmentMembers(
                departmentId, scopedPersonId(authentication, personId), status, activeOnly
        ), ApiResponses::departmentMembership);
    }

    @GetMapping("/departments/{departmentId}")
    public List<ApiResponses.DepartmentMembershipResponse> departmentMembersByDepartment(@PathVariable Integer departmentId,
                                                                                Authentication authentication) {
        requireStaff(authentication);
        return ApiResponses.list(membershipService.departmentMembers(departmentId, null, null, true), ApiResponses::departmentMembership);
    }

    @GetMapping("/departments/memberships/{membershipId}")
    public ApiResponses.DepartmentMembershipResponse departmentMembership(@PathVariable Integer membershipId,
                                                                    Authentication authentication) {
        var membership = membershipService.getDepartmentMembership(membershipId);
        requirePersonOrStaff(authentication, membership.getPersonId());
        return ApiResponses.departmentMembership(membership);
    }

    @PostMapping("/departments/{departmentId}")
    public ApiResponses.DepartmentMembershipResponse addDepartmentMember(@PathVariable Integer departmentId,
                                                                   @Valid @RequestBody MembershipRequest request) {
        return ApiResponses.departmentMembership(membershipService.addDepartmentMember(departmentId, request.personId(), request.role(), request.notes()));
    }

    @PutMapping("/departments/memberships/{membershipId}/status")
    public ApiResponses.DepartmentMembershipResponse updateDepartmentMembershipStatus(@PathVariable Integer membershipId,
                                                                                @Valid @RequestBody MembershipStatusRequest request) {
        return ApiResponses.departmentMembership(membershipService.updateDepartmentMembershipStatus(membershipId, request.status()));
    }

    @PutMapping("/departments/memberships/{membershipId}")
    public ApiResponses.DepartmentMembershipResponse updateDepartmentMembership(@PathVariable Integer membershipId,
                                                                          @Valid @RequestBody MembershipUpdateRequest request) {
        return ApiResponses.departmentMembership(membershipService.updateDepartmentMembership(membershipId, request.status(), request.notes()));
    }

    @GetMapping("/teams")
    public List<ApiResponses.TeamMembershipResponse> teamMembers(@RequestParam(required = false) Integer teamId,
                                                                   @RequestParam(required = false) Integer personId,
                                                                   @RequestParam(required = false) Integer status,
                                                                   @RequestParam(defaultValue = "true") boolean activeOnly,
                                                                   Authentication authentication) {
        return ApiResponses.list(membershipService.teamMembers(
                teamId, scopedPersonId(authentication, personId), status, activeOnly
        ), ApiResponses::teamMembership);
    }

    @PostMapping("/teams/{teamId}")
    public ApiResponses.TeamMembershipResponse addTeamMember(@PathVariable Integer teamId,
                                                               @Valid @RequestBody MembershipRequest request) {
        return ApiResponses.teamMembership(membershipService.addTeamMember(teamId, request.personId(), request.role(), request.notes()));
    }

    @GetMapping("/teams/{teamId}")
    public List<ApiResponses.TeamMembershipResponse> teamMembers(@PathVariable Integer teamId,
                                                                   Authentication authentication) {
        requireStaff(authentication);
        return ApiResponses.list(membershipService.teamMembers(teamId, null, null, true), ApiResponses::teamMembership);
    }

    @GetMapping("/teams/memberships/{membershipId}")
    public ApiResponses.TeamMembershipResponse teamMembership(@PathVariable Integer membershipId,
                                                                Authentication authentication) {
        var membership = membershipService.getTeamMembership(membershipId);
        requirePersonOrStaff(authentication, membership.getPersonId());
        return ApiResponses.teamMembership(membership);
    }

    @PutMapping("/teams/memberships/{membershipId}/status")
    public ApiResponses.TeamMembershipResponse updateTeamMembershipStatus(@PathVariable Integer membershipId,
                                                                            @Valid @RequestBody MembershipStatusRequest request) {
        return ApiResponses.teamMembership(membershipService.updateTeamMembershipStatus(membershipId, request.status()));
    }

    @PutMapping("/teams/memberships/{membershipId}")
    public ApiResponses.TeamMembershipResponse updateTeamMembership(@PathVariable Integer membershipId,
                                                                      @Valid @RequestBody MembershipUpdateRequest request) {
        return ApiResponses.teamMembership(membershipService.updateTeamMembership(membershipId, request.status(), request.notes()));
    }

    @GetMapping("/skills")
    public List<ApiResponses.SkillMembershipResponse> skillMembers(@RequestParam(required = false) Integer skillId,
                                                                       @RequestParam(required = false) Integer personId,
                                                                       @RequestParam(required = false) Integer status,
                                                                       @RequestParam(defaultValue = "true") boolean activeOnly,
                                                                       Authentication authentication) {
        return ApiResponses.list(membershipService.skillMembers(
                skillId, scopedPersonId(authentication, personId), status, activeOnly
        ), ApiResponses::skillMembership);
    }

    @GetMapping("/skills/{skillId}")
    public List<ApiResponses.SkillMembershipResponse> skillMembersBySkill(@PathVariable Integer skillId,
                                                                                Authentication authentication) {
        requireStaff(authentication);
        return ApiResponses.list(membershipService.skillMembers(skillId, null, null, true), ApiResponses::skillMembership);
    }

    @GetMapping("/skills/memberships/{membershipId}")
    public ApiResponses.SkillMembershipResponse skillMembership(@PathVariable Integer membershipId,
                                                                    Authentication authentication) {
        var membership = membershipService.getSkillMembership(membershipId);
        accessService.requireSkillMembershipRead(authentication, membershipId);
        return ApiResponses.skillMembership(membership);
    }

    @PostMapping("/skills/{skillId}")
    public ApiResponses.SkillMembershipResponse addSkillMember(@PathVariable Integer skillId,
                                                                   @Valid @RequestBody MembershipRequest request) {
        return ApiResponses.skillMembership(membershipService.addSkillMember(skillId, request.personId(), request.role(), request.notes()));
    }

    @PutMapping("/skills/memberships/{membershipId}/status")
    public ApiResponses.SkillMembershipResponse updateSkillMembershipStatus(@PathVariable Integer membershipId,
                                                                                @Valid @RequestBody MembershipStatusRequest request) {
        return ApiResponses.skillMembership(membershipService.updateSkillMembershipStatus(membershipId, request.status()));
    }

    @PutMapping("/skills/memberships/{membershipId}")
    public ApiResponses.SkillMembershipResponse updateSkillMembership(@PathVariable Integer membershipId,
                                                                          @Valid @RequestBody MembershipUpdateRequest request) {
        return ApiResponses.skillMembership(membershipService.updateSkillMembership(membershipId, request.status(), request.notes()));
    }

    public record MembershipRequest(
            @NotNull Integer personId,
            int role,
            @Size(max = 1000) String notes
    ) {
    }

    public record MembershipStatusRequest(int status) {
    }

    public record MembershipUpdateRequest(
            int status,
            @Size(max = 1000) String notes
    ) {
    }

    private Integer scopedPersonId(Authentication authentication, Integer requestedPersonId) {
        if (accessService.isAdmin(authentication)) {
            return requestedPersonId;
        }
        Integer currentPersonId = accessService.currentPersonId(authentication);
        if (requestedPersonId != null && !currentPersonId.equals(requestedPersonId)) {
            throw new AccessDeniedException("Memberships of another person are not available.");
        }
        return currentPersonId;
    }

    private void requireStaff(Authentication authentication) {
        if (!accessService.isAdmin(authentication)) {
            throw new AccessDeniedException("This membership list is available to administrators only.");
        }
    }

    private void requirePersonOrStaff(Authentication authentication, Integer personId) {
        if (!accessService.isAdmin(authentication)
                && !accessService.currentPersonId(authentication).equals(personId)) {
            throw new AccessDeniedException("Membership belongs to another person.");
        }
    }
}
