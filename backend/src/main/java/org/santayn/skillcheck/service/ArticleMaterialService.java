package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.santayn.skillcheck.repository.ArticleMaterialRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ArticleMaterialService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ArticleMaterialService.class);

    private final ArticleRepository articleRepository;
    private final ArticleMaterialRepository articleMaterialRepository;

    @Value("${app.storage.article-materials-dir:uploads/article-materials}")
    private String articleMaterialsDir;

    @Transactional(readOnly = true)
    public List<ArticleMaterial> findByArticleId(Integer articleId) {
        requireArticle(articleId);
        return articleMaterialRepository.findByCourseArticleIdOrderByIdAsc(articleId);
    }

    @Transactional
    public List<ArticleMaterial> upload(Integer articleId, List<MultipartFile> files) {
        Article article = requireArticle(articleId);
        List<MultipartFile> normalizedFiles = files == null
                ? List.of()
                : files.stream().filter(file -> file != null && !file.isEmpty()).toList();
        if (normalizedFiles.isEmpty()) {
            throw new IllegalArgumentException("At least one file is required.");
        }

        Path articleDir = articleDirectory(article.getId());
        List<ArticleMaterial> saved = new ArrayList<>();
        for (MultipartFile file : normalizedFiles) {
            String originalName = normalizeOriginalFileName(file.getOriginalFilename());
            String storedName = UUID.randomUUID() + "-" + originalName;
            Path target = articleDir.resolve(storedName).normalize();
            if (!target.startsWith(articleDir)) {
                throw new IllegalArgumentException("Invalid file path.");
            }
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException error) {
                throw new IllegalStateException("Failed to save article file: " + originalName, error);
            }

            ArticleMaterial material = new ArticleMaterial();
            material.setCourseArticleId(article.getId());
            material.setFileName(originalName);
            material.setStoredPath(materialsRoot().relativize(target).toString().replace('\\', '/'));
            material.setContentType(StringUtils.hasText(file.getContentType()) ? file.getContentType() : null);
            material.setSizeBytes(file.getSize());
            material.setUploadedAtUtc(Instant.now());
            saved.add(articleMaterialRepository.save(material));
        }
        return saved;
    }

    /** Сохраняет файл, созданный сервером (например, презентацию), как материал статьи. */
    @Transactional
    public ArticleMaterial saveGenerated(Integer articleId, String fileName, String contentType, byte[] content) {
        Article article = requireArticle(articleId);
        String originalName = normalizeOriginalFileName(fileName);
        Path articleDir = articleDirectory(article.getId());
        Path target = articleDir.resolve(UUID.randomUUID() + "-" + originalName).normalize();
        if (!target.startsWith(articleDir)) {
            throw new IllegalArgumentException("Invalid file path.");
        }
        try {
            Files.write(target, content);
        } catch (IOException error) {
            throw new IllegalStateException("Failed to save article file: " + originalName, error);
        }
        ArticleMaterial material = new ArticleMaterial();
        material.setCourseArticleId(article.getId());
        material.setFileName(originalName);
        material.setStoredPath(materialsRoot().relativize(target).toString().replace('\\', '/'));
        material.setContentType(contentType);
        material.setSizeBytes(content.length);
        material.setUploadedAtUtc(Instant.now());
        return articleMaterialRepository.save(material);
    }

    @Transactional
    public void delete(Integer articleId, Integer materialId) {
        ArticleMaterial material = articleMaterialRepository.findByIdAndCourseArticleId(materialId, articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article material not found: " + materialId));
        articleMaterialRepository.delete(material);
        deleteFilesAfterCommit(List.of(resolveMaterialPath(material)), null);
    }

    /**
     * Удаляет все материалы статьи в текущей транзакции. Файлы стираются только после коммита:
     * при откате строки вернутся, и файлы для них должны остаться на диске.
     */
    @Transactional
    public void deleteAllForArticle(Integer articleId) {
        List<ArticleMaterial> materials = articleMaterialRepository.findByCourseArticleIdOrderByIdAsc(articleId);
        List<Path> files = new ArrayList<>();
        for (ArticleMaterial material : materials) {
            try {
                files.add(resolveMaterialPath(material));
            } catch (IllegalArgumentException error) {
                LOGGER.warn("Skipping article material {} with invalid stored path", material.getId());
            }
        }
        articleMaterialRepository.deleteAll(materials);
        deleteFilesAfterCommit(files, materialsRoot().resolve("article-" + articleId).normalize());
    }

    private void deleteFilesAfterCommit(List<Path> files, Path directoryToRemoveIfEmpty) {
        Runnable cleanup = () -> {
            for (Path file : files) {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException error) {
                    // Строка уже удалена: оставшийся файл — только мусор на диске, ошибку запросу не возвращаем.
                    LOGGER.warn("Failed to delete article material file {}", file, error);
                }
            }
            if (directoryToRemoveIfEmpty != null) {
                try {
                    Files.deleteIfExists(directoryToRemoveIfEmpty);
                } catch (IOException error) {
                    // Каталог не пуст (посторонние файлы) или занят — оставляем.
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cleanup.run();
                }
            });
        } else {
            cleanup.run();
        }
    }

    @Transactional(readOnly = true)
    public StoredArticleMaterial load(Integer articleId, Integer materialId) {
        requireArticle(articleId);
        ArticleMaterial material = articleMaterialRepository.findByIdAndCourseArticleId(materialId, articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article material not found: " + materialId));
        Path path = resolveMaterialPath(material);
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new IllegalArgumentException("Article material file not found: " + material.getFileName());
        }
        return new StoredArticleMaterial(material, path);
    }

    private Article requireArticle(Integer articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));
    }

    private Path materialsRoot() {
        Path root = Path.of(articleMaterialsDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException error) {
            throw new IllegalStateException("Failed to initialize article materials directory.", error);
        }
        return root;
    }

    private Path articleDirectory(Integer articleId) {
        Path directory = materialsRoot().resolve("article-" + articleId).normalize();
        try {
            Files.createDirectories(directory);
        } catch (IOException error) {
            throw new IllegalStateException("Failed to initialize article directory: " + articleId, error);
        }
        return directory;
    }

    private Path resolveMaterialPath(ArticleMaterial material) {
        Path path = materialsRoot().resolve(material.getStoredPath()).normalize();
        if (!path.startsWith(materialsRoot())) {
            throw new IllegalArgumentException("Invalid stored article material path.");
        }
        return path;
    }

    private static String normalizeOriginalFileName(String originalFilename) {
        String cleaned = StringUtils.cleanPath(originalFilename == null ? "" : originalFilename).trim();
        if (!StringUtils.hasText(cleaned)) {
            return "article-file.bin";
        }
        cleaned = cleaned.replace('\\', '_').replace('/', '_');
        if (".".equals(cleaned) || "..".equals(cleaned)) {
            return "article-file.bin";
        }
        return cleaned.toLowerCase(Locale.ROOT).endsWith(".") ? cleaned + "bin" : cleaned;
    }

    public record StoredArticleMaterial(ArticleMaterial material, Path path) {
    }
}
