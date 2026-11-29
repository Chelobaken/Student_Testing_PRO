package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.service.AssessmentService;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/assessments")
public class AssessmentRestController {

    private final AssessmentService assessmentService;
    private final CurrentUserAccessService accessService;

    public AssessmentRestController(AssessmentService assessmentService, CurrentUserAccessService accessService) {
        this.assessmentService = assessmentService;
        this.accessService = accessService;
    }

    @GetMapping
    public List<ApiResponses.AssessmentResponse> all(@RequestParam(required = false) Integer skillId,
                                               Authentication authentication) {
        boolean admin = accessService.isAdmin(authentication);
        if (!admin) {
            if (skillId == null) {
                throw new AccessDeniedException("Mentor assessment queries require skillId.");
            }
            accessService.requireSkillOwner(authentication, skillId);
        }
        var assessments = assessmentService.findAll(skillId);
        if (!admin) {
            assessments = assessments.stream()
                    .filter(assessment -> accessService.canManageAssessment(authentication, assessment.getId()))
                    .toList();
        }
        return ApiResponses.list(assessments, ApiResponses::assessment);
    }

    @GetMapping("/{id}")
    public ApiResponses.AssessmentResponse one(@PathVariable Integer id, Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, id);
        return ApiResponses.assessment(assessmentService.get(id));
    }

    @PostMapping
    public ApiResponses.AssessmentResponse create(@Valid @RequestBody AssessmentRequest request, Authentication authentication) {
        requireSelectionRuleOwners(request.selectionRules(), authentication);
        Integer authorPersonId = accessService.isAdmin(authentication)
                ? null
                : accessService.currentPersonId(authentication);
        Assessment assessment = assessmentService.create(
                request.title(),
                request.description(),
                request.duration(),
                request.attemptsAllowed(),
                request.questionCount(),
                selectionRuleInputs(request.selectionRules()),
                authorPersonId
        );
        if (request.showAiFeedback() != null) {
            assessment = assessmentService.updateShowAiFeedback(assessment.getId(), request.showAiFeedback());
        }
        return ApiResponses.assessment(assessment);
    }

    @PutMapping("/{id}")
    public ApiResponses.AssessmentResponse update(@PathVariable Integer id,
                                            @Valid @RequestBody AssessmentUpdateRequest request,
                                            Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, id);
        Assessment assessment = assessmentService.update(
                id,
                request.title(),
                request.description(),
                request.duration(),
                request.attemptsAllowed(),
                request.questionCount()
        );
        // null — старый клиент не знает о настройке: оставляем как есть.
        if (request.showAiFeedback() != null) {
            assessment = assessmentService.updateShowAiFeedback(id, request.showAiFeedback());
        }
        return ApiResponses.assessment(assessment);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, id);
        assessmentService.delete(id);
    }

    @GetMapping("/{assessmentId}/selection-rules")
    public List<ApiResponses.AssessmentQuestionSelectionRuleResponse> selectionRules(@PathVariable Integer assessmentId,
                                                                               Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, assessmentId);
        return ApiResponses.list(assessmentService.findSelectionRules(assessmentId), ApiResponses::assessmentQuestionSelectionRule);
    }

    @PutMapping("/{assessmentId}/selection-rules")
    public List<ApiResponses.AssessmentQuestionSelectionRuleResponse> replaceSelectionRules(
            @PathVariable Integer assessmentId,
            @Valid @RequestBody List<@Valid SelectionRuleRequest> request,
            Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, assessmentId);
        requireSelectionRuleOwners(request, authentication);
        return ApiResponses.list(
                assessmentService.replaceSelectionRules(assessmentId, selectionRuleInputs(request)),
                ApiResponses::assessmentQuestionSelectionRule
        );
    }

    @GetMapping("/assignments")
    public List<ApiResponses.AssessmentAssignmentResponse> assignments(@RequestParam(required = false) Integer assessmentId,
                                                                 @RequestParam(required = false) Integer courseVersionId,
                                                                 @RequestParam(required = false) Integer courseArticleId,
                                                                 @RequestParam(required = false) Integer mentoringAssignmentId,
                                                                 Authentication authentication) {
        if (!accessService.isAdmin(authentication)) {
            if (assessmentId == null) {
                throw new AccessDeniedException("Mentor assignment queries require assessmentId.");
            }
            accessService.requireAssessmentOwner(authentication, assessmentId);
        }
        return ApiResponses.list(
                assessmentService.findAssignments(assessmentId, courseVersionId, courseArticleId, mentoringAssignmentId),
                ApiResponses::assessmentAssignment
        );
    }

    @GetMapping("/assignments/{assignmentId}")
    public ApiResponses.AssessmentAssignmentResponse assignment(@PathVariable Integer assignmentId,
                                                          Authentication authentication) {
        var assignment = assessmentService.getAssignment(assignmentId);
        accessService.requireAssessmentOwner(authentication, assignment.getAssessmentId());
        return ApiResponses.assessmentAssignment(assignment);
    }

    @PostMapping("/{assessmentId}/assignments")
    public ApiResponses.AssessmentAssignmentResponse assign(@PathVariable Integer assessmentId,
                                                      @Valid @RequestBody AssignmentRequest request,
                                                      Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, assessmentId);
        requireAssignmentTargetOwner(request, authentication);
        return ApiResponses.assessmentAssignment(assessmentService.assign(
                assessmentId,
                request.scope(),
                request.courseVersionId(),
                request.courseArticleId(),
                request.mentoringAssignmentId(),
                request.availableFromUtc(),
                request.availableUntilUtc(),
                request.status()
        ));
    }

    @PutMapping("/assignments/{assignmentId}")
    public ApiResponses.AssessmentAssignmentResponse updateAssignment(@PathVariable Integer assignmentId,
                                                                @Valid @RequestBody AssignmentRequest request,
                                                                Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, assessmentService.getAssignment(assignmentId).getAssessmentId());
        requireAssignmentTargetOwner(request, authentication);
        return ApiResponses.assessmentAssignment(assessmentService.updateAssignment(
                assignmentId,
                request.scope(),
                request.courseVersionId(),
                request.courseArticleId(),
                request.mentoringAssignmentId(),
                request.availableFromUtc(),
                request.availableUntilUtc(),
                request.status()
        ));
    }

    @PutMapping("/assignments/{assignmentId}/status")
    public ApiResponses.AssessmentAssignmentResponse updateAssignmentStatus(@PathVariable Integer assignmentId,
                                                                      @Valid @RequestBody AssignmentStatusRequest request,
                                                                      Authentication authentication) {
        accessService.requireAssessmentOwner(authentication, assessmentService.getAssignment(assignmentId).getAssessmentId());
        return ApiResponses.assessmentAssignment(assessmentService.updateAssignmentStatus(assignmentId, request.status()));
    }

    @GetMapping("/attempts")
    public List<ApiResponses.AssessmentAttemptResponse> attempts(@RequestParam(required = false) Integer assessmentAssignmentId,
                                                           @RequestParam(required = false) Integer personId) {
        return ApiResponses.list(assessmentService.findAttempts(assessmentAssignmentId, personId), ApiResponses::assessmentAttempt);
    }

    @GetMapping("/attempts/{attemptId}")
    public ApiResponses.AssessmentAttemptResponse attempt(@PathVariable Integer attemptId) {
        return ApiResponses.assessmentAttempt(assessmentService.getAttempt(attemptId));
    }

    @PostMapping("/assignments/{assignmentId}/attempts")
    public ApiResponses.AssessmentAttemptResponse startAttempt(@PathVariable Integer assignmentId,
                                                         @Valid @RequestBody StartAttemptRequest request) {
        return ApiResponses.assessmentAttempt(assessmentService.startAttempt(
                assignmentId,
                request.personId(),
                request.mentoringAssignmentEnrollmentId()
        ));
    }

    @GetMapping("/attempts/{attemptId}/responses")
    public List<ApiResponses.QuestionAnswerResponse> responses(@PathVariable Integer attemptId) {
        return ApiResponses.list(assessmentService.findResponses(attemptId), ApiResponses::questionResponse);
    }

    @PostMapping("/attempts/{attemptId}/responses")
    public ApiResponses.QuestionAnswerResponse submitResponse(@PathVariable Integer attemptId,
                                                              @Valid @RequestBody ResponseRequest request) {
        return ApiResponses.questionResponse(assessmentService.submitResponse(
                attemptId,
                request.assessmentQuestionId(),
                request.answerText(),
                request.selectedOptionIds()
        ));
    }

    @GetMapping("/responses/{responseId}/selected-options")
    public List<ApiResponses.SelectedOptionResponse> selectedOptions(@PathVariable Long responseId) {
        return ApiResponses.list(assessmentService.findSelectedOptions(responseId), ApiResponses::selectedOption);
    }

    @PostMapping("/attempts/{attemptId}/complete")
    public ApiResponses.AssessmentAttemptResponse completeAttempt(@PathVariable Integer attemptId) {
        return ApiResponses.assessmentAttempt(assessmentService.completeAttempt(attemptId));
    }

    public record AssessmentRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime duration,
            @Positive int attemptsAllowed,
            @Positive int questionCount,
            List<@Valid SelectionRuleRequest> selectionRules,
            Boolean showAiFeedback
    ) {
    }

    public record AssessmentUpdateRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime duration,
            @Positive int attemptsAllowed,
            @Positive int questionCount,
            Boolean showAiFeedback
    ) {
    }

    public record SelectionRuleRequest(
            Integer courseArticleId,
            Integer topicId,
            @Positive int questionCount,
            @Min(0) int textQuestionCount,
            @Min(0) int singleAnswerQuestionCount,
            @Min(0) int multipleAnswerQuestionCount,
            @Min(0) int matchingQuestionCount,
            @Min(0) int ordinal
    ) {
    }

    public record AssignmentRequest(
            @Min(1) @Max(4) int scope,
            Integer courseVersionId,
            Integer courseArticleId,
            Integer mentoringAssignmentId,
            @NotNull
            Instant availableFromUtc,
            @NotNull
            Instant availableUntilUtc,
            @Min(1) @Max(4) int status
    ) {
    }

    public record AssignmentStatusRequest(
            @Min(1) @Max(4) int status
    ) {
    }

    public record StartAttemptRequest(
            @NotNull Integer personId,
            Integer mentoringAssignmentEnrollmentId
    ) {
    }

    public record ResponseRequest(
            @NotNull Long assessmentQuestionId,
            @Size(max = 4000) String answerText,
            List<Long> selectedOptionIds
    ) {
    }

    private static List<AssessmentService.SelectionRuleInput> selectionRuleInputs(List<SelectionRuleRequest> rules) {
        if (rules == null) {
            return List.of();
        }
        return rules.stream()
                .map(rule -> new AssessmentService.SelectionRuleInput(
                        rule.courseArticleId(),
                        rule.topicId(),
                        rule.questionCount(),
                        rule.textQuestionCount(),
                        rule.singleAnswerQuestionCount(),
                        rule.multipleAnswerQuestionCount(),
                        rule.matchingQuestionCount(),
                        rule.ordinal()
                ))
                .toList();
    }

    private void requireSelectionRuleOwners(List<SelectionRuleRequest> rules, Authentication authentication) {
        if (rules == null || accessService.isAdmin(authentication)) {
            return;
        }
        for (SelectionRuleRequest rule : rules) {
            boolean hasTarget = false;
            if (rule.topicId() != null) {
                accessService.requireTopicOwner(authentication, rule.topicId());
                hasTarget = true;
            }
            if (rule.courseArticleId() != null) {
                accessService.requireArticleOwner(authentication, rule.courseArticleId());
                hasTarget = true;
            }
            if (!hasTarget) {
                throw new AccessDeniedException("Selection rule must target an owned topic or article.");
            }
        }
    }

    private void requireAssignmentTargetOwner(AssignmentRequest request, Authentication authentication) {
        if (accessService.isAdmin(authentication)) {
            return;
        }
        switch (request.scope()) {
            case 1 -> throw new AccessDeniedException("Only an administrator may create global assessment assignments.");
            case 2 -> accessService.requireCourseVersionOwner(authentication, request.courseVersionId());
            case 3 -> accessService.requireArticleOwner(authentication, request.courseArticleId());
            case 4 -> accessService.requireMentoringAssignmentOwner(authentication, request.mentoringAssignmentId());
            default -> throw new IllegalArgumentException("Scope must be between 1 and 4.");
        }
    }
}
