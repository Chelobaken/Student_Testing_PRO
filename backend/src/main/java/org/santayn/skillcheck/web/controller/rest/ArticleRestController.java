package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.ArticleService;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/articles")
public class ArticleRestController {

    private final ArticleService articleService;
    private final CurrentUserAccessService accessService;

    public ArticleRestController(ArticleService articleService, CurrentUserAccessService accessService) {
        this.articleService = articleService;
        this.accessService = accessService;
    }

    @GetMapping
    public List<ApiResponses.ArticleResponse> all(@RequestParam(required = false) Integer skillId,
                                                  @RequestParam(required = false) Integer skillMembershipId,
                                                  @RequestParam(required = false) Integer courseVersionId,
                                                  Authentication authentication) {
        requirePlacementOwner(authentication, skillId, skillMembershipId, courseVersionId);
        return ApiResponses.list(
                articleService.findAll(skillId, skillMembershipId, courseVersionId),
                ApiResponses::article
        );
    }

    @GetMapping("/{id}")
    public ApiResponses.ArticleResponse one(@PathVariable Integer id, Authentication authentication) {
        accessService.requireArticleOwner(authentication, id);
        return ApiResponses.article(articleService.get(id));
    }

    @PostMapping
    public ApiResponses.ArticleResponse create(@Valid @RequestBody ArticleRequest request,
                                               Authentication authentication) {
        requirePlacementOwner(
                authentication, request.skillId(), request.skillMembershipId(), request.courseVersionId()
        );
        if (request.linkedAssessmentId() != null) {
            accessService.requireAssessmentOwner(authentication, request.linkedAssessmentId());
        }
        return ApiResponses.article(articleService.create(
                request.skillId(),
                request.skillMembershipId(),
                request.courseVersionId(),
                request.ordinal(),
                request.title(),
                request.description(),
                request.contentFolderKey(),
                request.linkedAssessmentId(),
                request.publicVisible(),
                request.body()
        ));
    }

    @PutMapping("/{id}")
    public ApiResponses.ArticleResponse update(@PathVariable Integer id,
                                               @Valid @RequestBody ArticleRequest request,
                                               Authentication authentication) {
        accessService.requireArticleOwner(authentication, id);
        requirePlacementOwner(
                authentication, request.skillId(), request.skillMembershipId(), request.courseVersionId()
        );
        if (request.linkedAssessmentId() != null) {
            accessService.requireAssessmentOwner(authentication, request.linkedAssessmentId());
        }
        return ApiResponses.article(articleService.update(
                id,
                request.skillId(),
                request.skillMembershipId(),
                request.courseVersionId(),
                request.ordinal(),
                request.title(),
                request.description(),
                request.contentFolderKey(),
                request.linkedAssessmentId(),
                request.publicVisible(),
                request.body()
        ));
    }

    @PutMapping("/{id}/linked-assessment")
    public ApiResponses.ArticleResponse updateLinkedAssessment(@PathVariable Integer id,
                                                         @Valid @RequestBody LinkedAssessmentRequest request,
                                                         Authentication authentication) {
        accessService.requireArticleOwner(authentication, id);
        if (request.linkedAssessmentId() != null) {
            accessService.requireAssessmentOwner(authentication, request.linkedAssessmentId());
        }
        return ApiResponses.article(articleService.updateLinkedAssessment(id, request.linkedAssessmentId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, Authentication authentication) {
        accessService.requireArticleOwner(authentication, id);
        articleService.delete(id);
    }

    public record ArticleRequest(
            Integer skillId,
            Integer skillMembershipId,
            Integer courseVersionId,
            @Positive int ordinal,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            @NotBlank @Size(max = 255) String contentFolderKey,
            Integer linkedAssessmentId,
            boolean publicVisible,
            // Текст статьи в Markdown. null — не менять (старые клиенты), пустая строка — удалить.
            @Size(max = 200000) String body
    ) {
    }

    public record LinkedAssessmentRequest(
            Integer linkedAssessmentId
    ) {
    }

    private void requirePlacementOwner(Authentication authentication,
                                       Integer skillId,
                                       Integer skillMembershipId,
                                       Integer courseVersionId) {
        if (accessService.isAdmin(authentication)) {
            return;
        }
        boolean hasOwnedPlacement = false;
        if (skillMembershipId != null) {
            accessService.requireSkillMembershipOwner(authentication, skillMembershipId);
            hasOwnedPlacement = true;
        }
        if (courseVersionId != null) {
            accessService.requireCourseVersionOwner(authentication, courseVersionId);
            hasOwnedPlacement = true;
        }
        if (!hasOwnedPlacement && skillId != null) {
            throw new AccessDeniedException(
                    "Mentor article queries require an owned skillMembershipId or courseVersionId."
            );
        }
        if (!hasOwnedPlacement) {
            throw new AccessDeniedException("Article queries require an owned placement filter.");
        }
    }
}
