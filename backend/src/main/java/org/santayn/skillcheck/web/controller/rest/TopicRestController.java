package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.service.TopicService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/topics")
public class TopicRestController {

    private final TopicService topicService;
    private final CurrentUserAccessService accessService;

    public TopicRestController(TopicService topicService, CurrentUserAccessService accessService) {
        this.topicService = topicService;
        this.accessService = accessService;
    }

    @GetMapping
    public List<ApiResponses.TopicResponse> all(@RequestParam(required = false) Integer skillId,
                                                @RequestParam(required = false) Integer courseArticleId,
                                                @RequestParam(required = false) Integer skillMembershipId,
                                                Authentication authentication) {
        if (!accessService.isAdmin(authentication)) {
            if (skillMembershipId == null) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Mentor topic queries require skillMembershipId."
                );
            }
            accessService.requireSkillMembershipOwner(authentication, skillMembershipId);
            if (courseArticleId != null) {
                accessService.requireArticleOwner(authentication, courseArticleId);
            }
        }
        return ApiResponses.list(topicService.findAll(skillId, courseArticleId, skillMembershipId), ApiResponses::topic);
    }

    @GetMapping("/{id}")
    public ApiResponses.TopicResponse one(@PathVariable Integer id, Authentication authentication) {
        accessService.requireTopicOwner(authentication, id);
        return ApiResponses.topic(topicService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponses.TopicResponse create(@Valid @RequestBody TopicRequest request, Authentication authentication) {
        accessService.requireSkillMembershipOwner(authentication, request.skillMembershipId());
        if (request.courseArticleId() != null) {
            accessService.requireArticleOwner(authentication, request.courseArticleId());
        }
        return ApiResponses.topic(topicService.create(
                request.skillId(),
                request.courseArticleId(),
                request.skillMembershipId(),
                request.ordinal(),
                request.name(),
                request.description()
        ));
    }

    @PutMapping("/{id}")
    public ApiResponses.TopicResponse update(@PathVariable Integer id,
                                             @Valid @RequestBody TopicRequest request,
                                             Authentication authentication) {
        accessService.requireTopicOwner(authentication, id);
        accessService.requireSkillMembershipOwner(authentication, request.skillMembershipId());
        if (request.courseArticleId() != null) {
            accessService.requireArticleOwner(authentication, request.courseArticleId());
        }
        return ApiResponses.topic(topicService.update(
                id,
                request.skillId(),
                request.courseArticleId(),
                request.skillMembershipId(),
                request.ordinal(),
                request.name(),
                request.description()
        ));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, Authentication authentication) {
        accessService.requireTopicOwner(authentication, id);
        topicService.delete(id);
    }

    public record TopicRequest(
            Integer skillId,
            Integer courseArticleId,
            @NotNull Integer skillMembershipId,
            @Positive int ordinal,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String description
    ) {
    }
}
