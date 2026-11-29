package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.service.ResponseReviewService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/** Проверка ответов наставником: очередь «На проверку» и ручная оценка. */
@RestController
@RequestMapping("/api/v1/results/mentor")
public class ReviewRestController {

    private final ResponseReviewService reviewService;
    private final CurrentUserAccessService accessService;

    public ReviewRestController(ResponseReviewService reviewService, CurrentUserAccessService accessService) {
        this.reviewService = reviewService;
        this.accessService = accessService;
    }

    @GetMapping("/review")
    public ResponseReviewService.ReviewQueue queue(@RequestParam(required = false) String status,
                                                   @RequestParam(required = false) Integer assessmentId,
                                                   Authentication authentication) {
        return reviewService.queue(mentorScope(authentication), status, assessmentId);
    }

    @PutMapping("/responses/{responseId}/grade")
    public ResponseReviewService.ReviewItem grade(@PathVariable Long responseId,
                                                  @Valid @RequestBody GradeRequest request,
                                                  Authentication authentication) {
        return reviewService.grade(
                mentorScope(authentication),
                accessService.currentUser(authentication).personId(),
                responseId,
                request.awardedPoints(),
                request.comment()
        );
    }

    @PostMapping("/responses/{responseId}/accept")
    public ResponseReviewService.ReviewItem accept(@PathVariable Long responseId, Authentication authentication) {
        return reviewService.accept(
                mentorScope(authentication),
                accessService.currentUser(authentication).personId(),
                responseId
        );
    }

    @PostMapping("/responses/{responseId}/ai-regrade")
    public ResponseReviewService.ReviewItem regrade(@PathVariable Long responseId, Authentication authentication) {
        return reviewService.regrade(mentorScope(authentication), responseId);
    }

    /** null — администратор: видит ответы по всем ассессментам. */
    private Integer mentorScope(Authentication authentication) {
        return accessService.isAdmin(authentication) ? null : accessService.currentPersonId(authentication);
    }

    public record GradeRequest(@NotNull BigDecimal awardedPoints, @Size(max = 2000) String comment) {
    }
}
