package org.santayn.skillcheck.web.controller.rest;

import jakarta.validation.Valid;
import org.santayn.skillcheck.service.ArticleMaterialService;
import org.santayn.skillcheck.service.ArticleAssessmentLinkService;
import org.santayn.skillcheck.service.CurrentUserAccessService;
import org.santayn.skillcheck.service.article.ArticleTextExportService;
import org.santayn.skillcheck.web.dto.platform.ApiResponses;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/articles")
public class ArticleContentRestController {

    private final ArticleAssessmentLinkService articleAssessmentLinkService;
    private final ArticleMaterialService articleMaterialService;
    private final CurrentUserAccessService accessService;
    private final ArticleTextExportService articleTextExportService;

    public ArticleContentRestController(ArticleAssessmentLinkService articleAssessmentLinkService,
                                        ArticleMaterialService articleMaterialService,
                                        CurrentUserAccessService accessService,
                                        ArticleTextExportService articleTextExportService) {
        this.articleAssessmentLinkService = articleAssessmentLinkService;
        this.articleMaterialService = articleMaterialService;
        this.accessService = accessService;
        this.articleTextExportService = articleTextExportService;
    }

    @GetMapping("/{id}/assessments")
    public List<ApiResponses.AssessmentResponse> linkedAssessments(@PathVariable Integer id, Authentication authentication) {
        accessService.requireArticleOwner(authentication, id);
        return ApiResponses.list(articleAssessmentLinkService.findAssessmentsByArticleId(id), ApiResponses::assessment);
    }

    @PutMapping("/{id}/assessments")
    public List<ApiResponses.AssessmentResponse> replaceLinkedAssessments(@PathVariable Integer id,
                                                              @Valid @RequestBody ArticleAssessmentsRequest request,
                                                              Authentication authentication) {
        accessService.requireArticleOwner(authentication, id);
        if (request.assessmentIds() != null) {
            request.assessmentIds().forEach(assessmentId -> accessService.requireAssessmentOwner(authentication, assessmentId));
        }
        return ApiResponses.list(
                articleAssessmentLinkService.replaceArticleAssessments(id, request.assessmentIds()),
                ApiResponses::assessment
        );
    }

    @GetMapping("/{articleId}/materials")
    public List<ApiResponses.ArticleMaterialResponse> materials(@PathVariable Integer articleId,
                                                                Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        return ApiResponses.list(articleMaterialService.findByArticleId(articleId), ApiResponses::articleMaterial);
    }

    @PostMapping(value = "/{articleId}/materials", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public List<ApiResponses.ArticleMaterialResponse> uploadMaterials(@PathVariable Integer articleId,
                                                                      @RequestParam("files") List<MultipartFile> files,
                                                                      Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        articleMaterialService.upload(articleId, files);
        return ApiResponses.list(articleMaterialService.findByArticleId(articleId), ApiResponses::articleMaterial);
    }

    @DeleteMapping("/{articleId}/materials/{materialId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMaterial(@PathVariable Integer articleId,
                               @PathVariable Integer materialId,
                               Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        articleMaterialService.delete(articleId, materialId);
    }

    @GetMapping("/{articleId}/materials/{materialId}/download")
    public ResponseEntity<Resource> downloadMaterial(@PathVariable Integer articleId,
                                                     @PathVariable Integer materialId,
                                                     Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        ArticleMaterialService.StoredArticleMaterial storedMaterial = articleMaterialService.load(articleId, materialId);
        Resource resource = new FileSystemResource(storedMaterial.path());
        MediaType mediaType = MediaTypeFactory.getMediaType(storedMaterial.material().getFileName())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(storedMaterial.material().getFileName(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .contentType(mediaType)
                .contentLength(storedMaterial.material().getSizeBytes())
                .body(resource);
    }

    @GetMapping("/{articleId}/text/export")
    public ResponseEntity<byte[]> exportText(@PathVariable Integer articleId,
                                             @RequestParam(defaultValue = "docx") String format,
                                             Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        return ArticleTextExportService.download(articleTextExportService.export(articleId, format));
    }

    @PostMapping("/{articleId}/text/materials")
    public List<ApiResponses.ArticleMaterialResponse> saveTextAsMaterial(@PathVariable Integer articleId,
                                                                         @RequestParam(defaultValue = "docx") String format,
                                                                         Authentication authentication) {
        accessService.requireArticleOwner(authentication, articleId);
        articleTextExportService.saveAsMaterial(articleId, format);
        return ApiResponses.list(articleMaterialService.findByArticleId(articleId), ApiResponses::articleMaterial);
    }

    public record ArticleAssessmentsRequest(List<Integer> assessmentIds) {
    }
}
