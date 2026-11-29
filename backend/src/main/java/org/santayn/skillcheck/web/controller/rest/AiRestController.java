package org.santayn.skillcheck.web.controller.rest;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.santayn.skillcheck.models.ai.AiJob;
import org.santayn.skillcheck.models.ai.AiJobStatus;
import org.santayn.skillcheck.models.ai.AiJobType;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.service.ai.AiFileStorage;
import org.santayn.skillcheck.service.ai.AiImageClient;
import org.santayn.skillcheck.service.ai.AiJobService;
import org.santayn.skillcheck.service.ai.AiOcrService;
import org.santayn.skillcheck.service.ai.AiProperties;
import org.santayn.skillcheck.service.ai.ImageGenerationService;
import org.santayn.skillcheck.service.ai.ImageSearchService;
import org.santayn.skillcheck.service.ai.ArticleScanService;
import org.santayn.skillcheck.service.ai.PresentationBuildService;
import org.santayn.skillcheck.service.ai.PresentationOutlineService;
import org.santayn.skillcheck.service.ai.RemoteImageFetcher;
import org.santayn.skillcheck.service.ai.TextAnswerGradingService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

/** ИИ для наставника: проверка ответов, сканы статей, презентации. */
@RestController
@RequestMapping("/api/v1/ai")
public class AiRestController {

    static final String IMAGE_SOURCES_UNAVAILABLE_HEADER = "X-Image-Sources-Unavailable";

    private final AiProperties properties;
    private final AiJobService jobService;
    private final AiOcrService ocrService;
    private final AiImageClient imageClient;
    private final AiFileStorage fileStorage;
    private final TextAnswerGradingService gradingService;
    private final ArticleScanService articleScanService;
    private final PresentationOutlineService outlineService;
    private final PresentationBuildService buildService;
    private final ImageSearchService imageSearchService;
    private final ImageGenerationService imageGenerationService;
    private final RemoteImageFetcher imageFetcher;
    private final CurrentUserAccessService accessService;

    public AiRestController(AiProperties properties,
                            AiJobService jobService,
                            AiOcrService ocrService,
                            AiImageClient imageClient,
                            AiFileStorage fileStorage,
                            TextAnswerGradingService gradingService,
                            ArticleScanService articleScanService,
                            PresentationOutlineService outlineService,
                            PresentationBuildService buildService,
                            ImageSearchService imageSearchService,
                            ImageGenerationService imageGenerationService,
                            RemoteImageFetcher imageFetcher,
                            CurrentUserAccessService accessService) {
        this.properties = properties;
        this.jobService = jobService;
        this.ocrService = ocrService;
        this.imageClient = imageClient;
        this.fileStorage = fileStorage;
        this.gradingService = gradingService;
        this.articleScanService = articleScanService;
        this.outlineService = outlineService;
        this.buildService = buildService;
        this.imageSearchService = imageSearchService;
        this.imageGenerationService = imageGenerationService;
        this.imageFetcher = imageFetcher;
        this.accessService = accessService;
    }

    /** Что из ИИ доступно — клиенты показывают только работающие кнопки. Расход — в отчёте администратора. */
    @GetMapping("/status")
    public AiStatusResponse status() {
        boolean api = properties.textEnabled();
        boolean grading = gradingService.isAiGradingAvailable();
        boolean criteria = gradingService.isCriteriaSuggestionAvailable();
        boolean articleScan = articleScanService.isAvailable();
        return new AiStatusResponse(
                api || grading || criteria || articleScan,
                properties.normalizedProvider(),
                grading,
                articleScan,
                ocrService.engine(),
                api,
                imageClient.isAvailable(),
                imageSearchService.isAvailable(),
                criteria
        );
    }

    @GetMapping("/jobs/{jobId}")
    public AiJobService.AiJobResponse job(@PathVariable Long jobId, Authentication authentication) {
        return jobService.toResponse(requireOwnJob(jobId, authentication));
    }

    /** Сгенерированная картинка (для превью в редакторе презентации). */
    @GetMapping("/jobs/{jobId}/image")
    public ResponseEntity<byte[]> generatedImage(@PathVariable Long jobId, Authentication authentication) throws IOException {
        AiJob job = requireOwnJob(jobId, authentication);
        JsonNode result = jobService.readResult(job);
        if (!AiJobType.IMAGE_GENERATION.equals(job.getType())
                || job.getStatus() != AiJobStatus.DONE
                || result == null
                || !result.hasNonNull("path")) {
            throw new IllegalArgumentException("Картинка ещё не готова.");
        }
        Path path = fileStorage.resolve(result.path("path").asText());
        byte[] content = Files.readAllBytes(path);
        return ResponseEntity.ok()
                .contentType(path.toString().endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(content);
    }

    @PostMapping("/questions/criteria-suggestion")
    public CriteriaSuggestionResponse suggestCriteria(@Valid @RequestBody CriteriaSuggestionRequest request,
                                                      Authentication authentication) {
        return new CriteriaSuggestionResponse(gradingService.suggestCriteria(
                request.question(),
                request.correctAnswer(),
                request.points(),
                accessService.currentUser(authentication).personId()
        ));
    }

    @PostMapping(value = "/article-scans", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AiJobService.AiJobResponse scanArticle(@RequestParam("files") List<MultipartFile> files,
                                                  @RequestParam(required = false) Integer articleId,
                                                  @RequestParam(defaultValue = "false") boolean attachOriginals,
                                                  Authentication authentication) {
        if (articleId != null) {
            accessService.requireArticleOwner(authentication, articleId);
        }
        return jobService.toResponse(articleScanService.enqueue(
                accessService.currentUser(authentication).personId(),
                articleId,
                files,
                attachOriginals
        ));
    }

    @PostMapping("/articles/{articleId}/presentation-outline")
    public AiJobService.AiJobResponse presentationOutline(@PathVariable Integer articleId,
                                                          @Valid @RequestBody OutlineRequest request,
                                                          Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        return jobService.toResponse(outlineService.enqueue(
                accessService.currentUser(authentication).personId(),
                articleId,
                request.slideCount() == null ? 10 : request.slideCount(),
                request.instructions(),
                request.textAmount(),
                request.imageAmount()
        ));
    }

    @PostMapping("/articles/{articleId}/presentation")
    public AiJobService.AiJobResponse buildPresentation(@PathVariable Integer articleId,
                                                        @Valid @RequestBody BuildRequest request,
                                                        Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        return jobService.toResponse(buildService.enqueue(
                accessService.currentUser(authentication).personId(),
                articleId,
                request.outline(),
                request.withPdf() == null || request.withPdf(),
                request.autoImages() == null || request.autoImages()
        ));
    }

    @GetMapping("/images/search")
    public ResponseEntity<List<ImageSearchService.FoundImage>> searchImages(@RequestParam("q") String query,
                                                                            @RequestParam(defaultValue = "8") int limit) {
        ImageSearchService.SearchResult result = imageSearchService.search(query, limit);
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (!result.unavailableSources().isEmpty()) {
            // Список картинок остаётся прежним ответом; какие банки не ответили — в заголовке.
            response.header(IMAGE_SOURCES_UNAVAILABLE_HEADER, String.join(",", result.unavailableSources()));
        }
        return response.body(result.images());
    }

    /** Превью найденной картинки через сервер: браузер не ходит на внешние сайты (CSP img-src 'self'). */
    @GetMapping("/images/preview")
    public ResponseEntity<byte[]> previewImage(@RequestParam("url") String url) {
        RemoteImageFetcher.Image image = imageFetcher.fetch(url);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(6)).cachePrivate())
                .body(image.content());
    }

    @PostMapping("/images/generate")
    public AiJobService.AiJobResponse generateImage(@Valid @RequestBody GenerateImageRequest request,
                                                    Authentication authentication) {
        if (request.articleId() != null) {
            accessService.requireArticleOwner(authentication, request.articleId());
        }
        return jobService.toResponse(imageGenerationService.enqueue(
                accessService.currentUser(authentication).personId(),
                request.articleId(),
                request.prompt()
        ));
    }

    private AiJob requireOwnJob(Long jobId, Authentication authentication) {
        AiJob job = jobService.get(jobId);
        if (accessService.isAdmin(authentication)) {
            return job;
        }
        Integer personId = accessService.currentUser(authentication).personId();
        if (job.getOwnerPersonId() == null || !Objects.equals(job.getOwnerPersonId(), personId)) {
            throw new AccessDeniedException("AI job belongs to another user.");
        }
        return job;
    }

    public record AiStatusResponse(boolean enabled,
                                   String provider,
                                   boolean grading,
                                   boolean articleScan,
                                   String ocrEngine,
                                   boolean presentation,
                                   boolean imageGeneration,
                                   boolean imageSearch,
                                   boolean criteria) {
    }

    public record CriteriaSuggestionRequest(@NotBlank @Size(max = 2000) String question,
                                            @Size(max = 4000) String correctAnswer,
                                            BigDecimal points) {
    }

    public record CriteriaSuggestionResponse(String criteria) {
    }

    /** textAmount: short | medium | detailed; imageAmount: none | some | many. */
    public record OutlineRequest(Integer slideCount,
                                 @Size(max = 1000) String instructions,
                                 @Size(max = 20) String textAmount,
                                 @Size(max = 20) String imageAmount) {
    }

    public record BuildRequest(@NotNull JsonNode outline, Boolean withPdf, Boolean autoImages) {
    }

    public record GenerateImageRequest(@NotBlank @Size(max = 1000) String prompt, Integer articleId) {
    }
}
