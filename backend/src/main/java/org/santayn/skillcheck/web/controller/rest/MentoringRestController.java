package org.santayn.skillcheck.web.controller.rest;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.MentoringService;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/mentoring")
public class MentoringRestController {

    private final MentoringService mentoringService;
    private final CurrentUserAccessService accessService;

    public MentoringRestController(MentoringService mentoringService, CurrentUserAccessService accessService) {
        this.mentoringService = mentoringService;
        this.accessService = accessService;
    }

    @GetMapping("/load-types")
    public List<ApiResponses.MentoringLoadTypeResponse> loadTypes() {
        return ApiResponses.list(mentoringService.findLoadTypes(), ApiResponses::mentoringLoadType);
    }

    @GetMapping("/load-types/{loadTypeId}")
    public ApiResponses.MentoringLoadTypeResponse loadType(@PathVariable Integer loadTypeId) {
        return ApiResponses.mentoringLoadType(mentoringService.getLoadType(loadTypeId));
    }

    @PostMapping("/load-types")
    public ApiResponses.MentoringLoadTypeResponse createLoadType(@Valid @RequestBody LoadTypeRequest request) {
        return ApiResponses.mentoringLoadType(mentoringService.createLoadType(request.name(), request.description()));
    }

    @PutMapping("/load-types/{loadTypeId}")
    public ApiResponses.MentoringLoadTypeResponse updateLoadType(@PathVariable Integer loadTypeId,
                                                                @Valid @RequestBody LoadTypeRequest request) {
        return ApiResponses.mentoringLoadType(mentoringService.updateLoadType(loadTypeId, request.name(), request.description()));
    }

    @GetMapping("/skill-load-types")
    @Operation(operationId = "getSkillLoadTypes")
    public List<ApiResponses.SkillMembershipLoadTypeResponse> getSkillLoadTypes(
            @RequestParam(required = false) Integer skillMembershipId,
            @RequestParam(required = false) Integer mentoringLoadTypeId,
            Authentication authentication) {
        requireStaff(authentication);
        if (!accessService.isAdmin(authentication)) {
            if (skillMembershipId == null) {
                throw new AccessDeniedException("Mentor load-type queries require skillMembershipId.");
            }
            accessService.requireSkillMembershipOwner(authentication, skillMembershipId);
        }
        return ApiResponses.list(
                mentoringService.findSkillLoadTypes(skillMembershipId, mentoringLoadTypeId),
                ApiResponses::skillMembershipLoadType
        );
    }

    @PostMapping("/skill-memberships/{skillMembershipId}/load-types")
    public ApiResponses.SkillMembershipLoadTypeResponse addSkillLoadType(
            @PathVariable Integer skillMembershipId,
            @Valid @RequestBody SkillLoadTypeRequest request,
            Authentication authentication) {
        accessService.requireSkillMembershipOwner(authentication, skillMembershipId);
        return ApiResponses.skillMembershipLoadType(
                mentoringService.addSkillLoadType(skillMembershipId, request.mentoringLoadTypeId(), request.notes())
        );
    }

    @PutMapping("/skill-load-types/{skillLoadTypeId}/status")
    public ApiResponses.SkillMembershipLoadTypeResponse updateSkillLoadTypeStatus(
            @PathVariable Integer skillLoadTypeId,
            @Valid @RequestBody StatusRequest request,
            Authentication authentication) {
        accessService.requireSkillLoadTypeOwner(authentication, skillLoadTypeId);
        return ApiResponses.skillMembershipLoadType(mentoringService.updateSkillLoadTypeStatus(skillLoadTypeId, request.status()));
    }

    @PutMapping("/skill-load-types/{skillLoadTypeId}")
    public ApiResponses.SkillMembershipLoadTypeResponse updateSkillLoadType(
            @PathVariable Integer skillLoadTypeId,
            @Valid @RequestBody SkillLoadTypeUpdateRequest request,
            Authentication authentication) {
        accessService.requireSkillLoadTypeOwner(authentication, skillLoadTypeId);
        return ApiResponses.skillMembershipLoadType(
                mentoringService.updateSkillLoadType(skillLoadTypeId, request.status(), request.notes())
        );
    }

    @GetMapping("/assignments")
    public List<ApiResponses.MentoringAssignmentResponse> assignments(@RequestParam(required = false) Integer teamId,
                                                                     @RequestParam(required = false) Integer skillMembershipId,
                                                                     @RequestParam(required = false) Integer courseVersionId,
                                                                     @RequestParam(required = false) Integer departmentId,
                                                                     @RequestParam(required = false) Integer loadTypeId,
                                                                     @RequestParam(required = false) Integer level,
                                                                     @RequestParam(required = false) Integer period,
                                                                     @RequestParam(required = false) Integer planYear,
                                                                     @RequestParam(required = false) Integer status,
                                                                     Authentication authentication) {
        if (!accessService.isAdmin(authentication)) {
            if (skillMembershipId != null && accessService.isMentor(authentication)) {
                accessService.requireSkillMembershipOwner(authentication, skillMembershipId);
            } else if (teamId != null) {
                accessService.requireTeamMember(authentication, teamId);
            } else {
                throw new AccessDeniedException(
                        "Assignment queries require an owned skillMembershipId or current teamId."
                );
            }
        }
        return ApiResponses.list(
                mentoringService.findAssignments(
                        teamId,
                        skillMembershipId,
                        courseVersionId,
                        departmentId,
                        loadTypeId,
                        level,
                        period,
                        planYear,
                        status
                ),
                ApiResponses::mentoringAssignment
        );
    }

    @GetMapping("/assignments/{id}")
    public ApiResponses.MentoringAssignmentResponse assignment(@PathVariable Integer id,
                                                              Authentication authentication) {
        accessService.requireMentoringAssignmentAccess(authentication, id);
        return ApiResponses.mentoringAssignment(mentoringService.getAssignment(id));
    }

    @PostMapping("/assignments")
    public ApiResponses.MentoringAssignmentResponse createAssignment(@Valid @RequestBody MentoringAssignmentRequest request,
                                                                    Authentication authentication) {
        accessService.requireSkillMembershipOwner(authentication, request.skillMembershipId());
        return ApiResponses.mentoringAssignment(mentoringService.createAssignment(
                request.skillMembershipId(),
                request.teamId(),
                request.loadTypeId(),
                request.courseVersionId(),
                request.period(),
                request.level(),
                request.planYear(),
                request.hoursPerWeek(),
                request.status(),
                request.notes()
        ));
    }

    @PutMapping("/assignments/{assignmentId}")
    public ApiResponses.MentoringAssignmentResponse updateAssignment(@PathVariable Integer assignmentId,
                                                                    @Valid @RequestBody MentoringAssignmentRequest request,
                                                                    Authentication authentication) {
        accessService.requireMentoringAssignmentOwner(authentication, assignmentId);
        accessService.requireSkillMembershipOwner(authentication, request.skillMembershipId());
        return ApiResponses.mentoringAssignment(mentoringService.updateAssignment(
                assignmentId,
                request.skillMembershipId(),
                request.teamId(),
                request.loadTypeId(),
                request.courseVersionId(),
                request.period(),
                request.level(),
                request.planYear(),
                request.hoursPerWeek(),
                request.status(),
                request.notes()
        ));
    }

    @PutMapping("/assignments/{assignmentId}/status")
    public ApiResponses.MentoringAssignmentResponse updateAssignmentStatus(@PathVariable Integer assignmentId,
                                                                          @Valid @RequestBody StatusRequest request,
                                                                          Authentication authentication) {
        accessService.requireMentoringAssignmentOwner(authentication, assignmentId);
        return ApiResponses.mentoringAssignment(mentoringService.updateAssignmentStatus(assignmentId, request.status()));
    }

    @GetMapping("/enrollments")
    public List<ApiResponses.MentoringAssignmentEnrollmentResponse> enrollments(
            @RequestParam(required = false) Integer mentoringAssignmentId,
            @RequestParam(required = false) Integer teamMembershipId,
            @RequestParam(required = false) Integer teamId,
            @RequestParam(required = false) Integer status,
            Authentication authentication) {
        if (!accessService.isAdmin(authentication)) {
            if (mentoringAssignmentId != null && accessService.isMentor(authentication)) {
                accessService.requireMentoringAssignmentOwner(authentication, mentoringAssignmentId);
            } else if (teamMembershipId != null) {
                accessService.requireTeamMembershipOwner(authentication, teamMembershipId);
            } else {
                throw new AccessDeniedException(
                        "Enrollment queries require an owned mentoringAssignmentId or teamMembershipId."
                );
            }
        }
        return ApiResponses.list(
                mentoringService.findEnrollments(mentoringAssignmentId, teamMembershipId, teamId, status),
                ApiResponses::mentoringAssignmentEnrollment
        );
    }

    @PostMapping("/assignments/{assignmentId}/enrollments")
    public ApiResponses.MentoringAssignmentEnrollmentResponse enroll(@PathVariable Integer assignmentId,
                                                                    @Valid @RequestBody EnrollmentRequest request,
                                                                    Authentication authentication) {
        accessService.requireMentoringAssignmentOwner(authentication, assignmentId);
        return ApiResponses.mentoringAssignmentEnrollment(mentoringService.enroll(assignmentId, request.teamMembershipId(), request.status()));
    }

    @PutMapping("/enrollments/{enrollmentId}/status")
    public ApiResponses.MentoringAssignmentEnrollmentResponse updateEnrollmentStatus(
            @PathVariable Integer enrollmentId,
            @Valid @RequestBody StatusRequest request,
            Authentication authentication) {
        accessService.requireEnrollmentAccess(authentication, enrollmentId);
        return ApiResponses.mentoringAssignmentEnrollment(mentoringService.updateEnrollmentStatus(enrollmentId, request.status()));
    }

    @GetMapping("/article-assignments")
    public List<ApiResponses.ArticleAssignmentResponse> articleAssignments(
            @RequestParam(required = false) Integer mentoringAssignmentId,
            @RequestParam(required = false) Integer courseArticleId,
            Authentication authentication) {
        requireStaff(authentication);
        if (!accessService.isAdmin(authentication)) {
            if (mentoringAssignmentId != null) {
                accessService.requireMentoringAssignmentOwner(authentication, mentoringAssignmentId);
            } else if (courseArticleId != null) {
                accessService.requireArticleOwner(authentication, courseArticleId);
            } else {
                throw new AccessDeniedException("Article assignment queries require an owned filter.");
            }
        }
        return ApiResponses.list(
                mentoringService.findArticleAssignments(mentoringAssignmentId, courseArticleId),
                ApiResponses::articleAssignment
        );
    }

    @PostMapping("/assignments/{assignmentId}/article-assignments")
    public ApiResponses.ArticleAssignmentResponse assignArticle(@PathVariable Integer assignmentId,
                                                                @Valid @RequestBody ArticleAssignmentRequest request,
                                                                Authentication authentication) {
        accessService.requireMentoringAssignmentOwner(authentication, assignmentId);
        accessService.requireArticleOwner(authentication, request.courseArticleId());
        return ApiResponses.articleAssignment(mentoringService.assignArticle(
                assignmentId,
                request.courseArticleId(),
                request.availableFromUtc(),
                request.dueToUtc(),
                request.closedAtUtc(),
                request.required(),
                request.minProgressPercent(),
                request.status()
        ));
    }

    @PutMapping("/article-assignments/{articleAssignmentId}")
    public ApiResponses.ArticleAssignmentResponse updateArticleAssignment(
            @PathVariable Integer articleAssignmentId,
            @Valid @RequestBody ArticleAssignmentRequest request,
            Authentication authentication) {
        accessService.requireArticleAssignmentOwner(authentication, articleAssignmentId);
        accessService.requireArticleOwner(authentication, request.courseArticleId());
        return ApiResponses.articleAssignment(mentoringService.updateArticleAssignment(
                articleAssignmentId,
                request.courseArticleId(),
                request.availableFromUtc(),
                request.dueToUtc(),
                request.closedAtUtc(),
                request.required(),
                request.minProgressPercent(),
                request.status()
        ));
    }

    @PutMapping("/article-assignments/{articleAssignmentId}/status")
    public ApiResponses.ArticleAssignmentResponse updateArticleAssignmentStatus(
            @PathVariable Integer articleAssignmentId,
            @Valid @RequestBody StatusRequest request,
            Authentication authentication) {
        accessService.requireArticleAssignmentOwner(authentication, articleAssignmentId);
        return ApiResponses.articleAssignment(mentoringService.updateArticleAssignmentStatus(articleAssignmentId, request.status()));
    }

    @GetMapping("/article-progress")
    public List<ApiResponses.EmployeeArticleProgressResponse> progress(
            @RequestParam(required = false) Integer articleAssignmentId,
            @RequestParam(required = false) Integer mentoringAssignmentEnrollmentId,
            Authentication authentication) {
        requireStaff(authentication);
        if (!accessService.isAdmin(authentication)) {
            if (articleAssignmentId != null) {
                accessService.requireArticleAssignmentOwner(authentication, articleAssignmentId);
            } else if (mentoringAssignmentEnrollmentId != null) {
                accessService.requireEnrollmentAccess(authentication, mentoringAssignmentEnrollmentId);
            } else {
                throw new AccessDeniedException("Progress queries require an owned filter.");
            }
        }
        return ApiResponses.list(
                mentoringService.findProgress(articleAssignmentId, mentoringAssignmentEnrollmentId),
                ApiResponses::employeeArticleProgress
        );
    }

    @PostMapping("/article-assignments/{articleAssignmentId}/progress")
    public ApiResponses.EmployeeArticleProgressResponse updateProgress(@PathVariable Integer articleAssignmentId,
                                                                      @Valid @RequestBody ProgressRequest request,
                                                                      Authentication authentication) {
        accessService.requireArticleAssignmentOwner(authentication, articleAssignmentId);
        accessService.requireEnrollmentAccess(authentication, request.mentoringAssignmentEnrollmentId());
        return ApiResponses.employeeArticleProgress(mentoringService.updateProgress(
                articleAssignmentId,
                request.mentoringAssignmentEnrollmentId(),
                request.progressPercent(),
                request.status(),
                request.completionSource(),
                accessService.currentPersonId(authentication),
                request.lastPositionSeconds(),
                request.timeSpentSeconds()
        ));
    }

    public record LoadTypeRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 1000) String description
    ) {
    }

    public record SkillLoadTypeRequest(
            @NotNull Integer mentoringLoadTypeId,
            @Size(max = 1000) String notes
    ) {
    }

    public record SkillLoadTypeUpdateRequest(
            @Min(1) @Max(3) int status,
            @Size(max = 1000) String notes
    ) {
    }

    public record MentoringAssignmentRequest(
            @NotNull Integer skillMembershipId,
            @NotNull Integer teamId,
            @NotNull Integer loadTypeId,
            Integer courseVersionId,
            @Min(1) @Max(2) int period,
            @Min(1) Integer level,
            @Min(2000) int planYear,
            @DecimalMin("0.00") BigDecimal hoursPerWeek,
            @Min(1) @Max(4) Integer status,
            @Size(max = 1000) String notes
    ) {
    }

    public record EnrollmentRequest(
            @NotNull Integer teamMembershipId,
            @Min(1) @Max(4) Integer status
    ) {
    }

    public record ArticleAssignmentRequest(
            @NotNull Integer courseArticleId,
            Instant availableFromUtc,
            Instant dueToUtc,
            Instant closedAtUtc,
            boolean required,
            @Min(0) @Max(100) int minProgressPercent,
            @Min(1) @Max(4) Integer status
    ) {
    }

    public record ProgressRequest(
            @NotNull Integer mentoringAssignmentEnrollmentId,
            @Min(0) @Max(100) int progressPercent,
            @Min(1) @Max(3) Integer status,
            @Min(1) @Max(3) Integer completionSource,
            @PositiveOrZero Long lastPositionSeconds,
            @PositiveOrZero Long timeSpentSeconds
    ) {
    }

    public record StatusRequest(
            @Min(1) @Max(4) int status
    ) {
    }

    private void requireStaff(Authentication authentication) {
        if (!accessService.isMentorOrAdmin(authentication)) {
            throw new AccessDeniedException("This mentoring resource is available to staff only.");
        }
    }
}
