package org.santayn.skillcheck.service.article;

import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.service.ArticleMaterialService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Текст статьи в Word или PDF: скачать или сохранить в материалы статьи. */
@Service
public class ArticleTextExportService {

    private static final String DOCX_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private final ArticleRepository articleRepository;
    private final ArticleTextExporter exporter;
    private final ArticleMaterialService articleMaterialService;

    public ArticleTextExportService(ArticleRepository articleRepository,
                                    ArticleTextExporter exporter,
                                    ArticleMaterialService articleMaterialService) {
        this.articleRepository = articleRepository;
        this.exporter = exporter;
        this.articleMaterialService = articleMaterialService;
    }

    @Transactional(readOnly = true)
    public ExportedFile export(Integer articleId, String format) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));
        String body = article.getBody();
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("У статьи нет текста — сначала заполните его.");
        }
        String title = exportTitle(article.getTitle());
        String baseName = safeFileName(title);
        return switch (normalizeFormat(format)) {
            case "pdf" -> new ExportedFile(exporter.toPdf(title, body), baseName + ".pdf", MediaType.APPLICATION_PDF_VALUE);
            default -> new ExportedFile(exporter.toDocx(title, body), baseName + ".docx", DOCX_TYPE);
        };
    }

    /** Сохраняет текст статьи файлом в её материалы — сотрудники скачают его вместе с остальными, в т. ч. без сети. */
    @Transactional
    public ArticleMaterial saveAsMaterial(Integer articleId, String format) {
        ExportedFile file = export(articleId, format);
        return articleMaterialService.saveGenerated(articleId, file.fileName(), file.contentType(), file.content());
    }

    public static ResponseEntity<byte[]> download(ExportedFile file) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.content().length)
                .body(file.content());
    }

    static String normalizeFormat(String format) {
        String value = format == null ? "" : format.trim().toLowerCase(Locale.ROOT);
        if (!value.equals("pdf") && !value.equals("docx")) {
            throw new IllegalArgumentException("Формат должен быть docx или pdf.");
        }
        return value;
    }

    /** Файл материалов — выгрузка текста этой же статьи (повторно читать его как источник незачем). */
    public static boolean isTextExportOf(String articleTitle, String fileName) {
        if (fileName == null) {
            return false;
        }
        String baseName = safeFileName(exportTitle(articleTitle));
        return fileName.equalsIgnoreCase(baseName + ".pdf") || fileName.equalsIgnoreCase(baseName + ".docx");
    }

    private static String exportTitle(String title) {
        return title == null || title.isBlank() ? "Статья" : title.trim();
    }

    static String safeFileName(String value) {
        String cleaned = value.replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim();
        return cleaned.length() > 100 ? cleaned.substring(0, 100).trim() : cleaned;
    }

    public record ExportedFile(byte[] content, String fileName, String contentType) {
    }
}
