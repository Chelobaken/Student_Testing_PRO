package org.santayn.skillcheck.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.santayn.skillcheck.models.ai.AiJob;
import org.santayn.skillcheck.models.ai.AiEngine;
import org.santayn.skillcheck.models.ai.AiJobStatus;
import org.santayn.skillcheck.models.ai.AiJobType;
import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.service.ArticleMaterialService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Сборка презентации по утверждённому плану: картинки (найденные, сгенерированные или из
 * материалов статьи) скачиваются, PPTX и PDF сохраняются в материалы статьи — их сразу видят
 * сотрудники и мобильное приложение (в том числе без сети). Если на слайде предложен поиск картинки,
 * а наставник её не выбрал, берётся первая подходящая находка в банке изображений.
 */
@Service
public class PresentationBuildService implements AiJobHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(PresentationBuildService.class);
    /** Столько слайдов даёт и план «весь текст статьи» длинного документа. */
    static final int MAX_SLIDES = ArticleSlideBuilder.MAX_SLIDES;
    private static final String PPTX_TYPE = "application/vnd.openxmlformats-officedocument.presentationml.presentation";

    private final AiJobService jobService;
    private final AiFileStorage fileStorage;
    private final RemoteImageFetcher imageFetcher;
    private final ImageSearchService imageSearchService;
    private final ArticleRepository articleRepository;
    private final ArticleMaterialService articleMaterialService;
    private final LocalAiClient localAiClient;

    public PresentationBuildService(AiJobService jobService,
                                    AiFileStorage fileStorage,
                                    RemoteImageFetcher imageFetcher,
                                    ImageSearchService imageSearchService,
                                    ArticleRepository articleRepository,
                                    ArticleMaterialService articleMaterialService,
                                    LocalAiClient localAiClient) {
        this.jobService = jobService;
        this.fileStorage = fileStorage;
        this.imageFetcher = imageFetcher;
        this.imageSearchService = imageSearchService;
        this.articleRepository = articleRepository;
        this.articleMaterialService = articleMaterialService;
        this.localAiClient = localAiClient;
    }

    @Transactional
    public AiJob enqueue(Integer ownerPersonId, Integer articleId, JsonNode outline, boolean withPdf) {
        return enqueue(ownerPersonId, articleId, outline, withPdf, true);
    }

    /** @param autoImages подобрать картинки слайдам, где предложен поиск, но картинка не выбрана */
    @Transactional
    public AiJob enqueue(Integer ownerPersonId, Integer articleId, JsonNode outline, boolean withPdf,
                         boolean autoImages) {
        if (!articleRepository.existsById(articleId)) {
            throw new IllegalArgumentException("Article not found: " + articleId);
        }
        if (outline == null || !outline.path("slides").isArray() || outline.path("slides").isEmpty()) {
            throw new IllegalArgumentException("В плане презентации нет слайдов.");
        }
        if (outline.path("slides").size() > MAX_SLIDES) {
            throw new IllegalArgumentException("В презентации может быть до " + MAX_SLIDES + " слайдов.");
        }
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("outline", outline);
        input.put("withPdf", withPdf);
        input.put("autoImages", autoImages);
        AiJob job = jobService.enqueue(AiJobType.PRESENTATION_BUILD, ownerPersonId, articleId.longValue(), input);
        job.setEngine(AiEngine.LOCAL);
        return job;
    }

    @Override
    public String type() {
        return AiJobType.PRESENTATION_BUILD;
    }

    @Override
    public int maxAttempts() {
        return 1;
    }

    @Override
    public Object handle(AiJob job, AiJobContext context) throws Exception {
        context.useEngine(AiEngine.LOCAL);
        JsonNode input = jobService.readInput(job);
        JsonNode outline = input.path("outline");
        Integer articleId = job.getTargetId().intValue();

        boolean autoImages = input.path("autoImages").asBoolean(true) && imageSearchService.isAvailable();
        Map<Integer, PptxPresentationBuilder.SlideImage> images = new HashMap<>();
        List<Integer> missingImages = new ArrayList<>();
        java.util.Set<String> usedImages = new java.util.HashSet<>();
        int index = 0;
        for (JsonNode slide : outline.path("slides")) {
            JsonNode image = slide.path("image");
            JsonNode selected = image.path("selected");
            PptxPresentationBuilder.SlideImage loaded = null;
            if (selected.isObject()) {
                context.progress("Загружаю картинку для слайда " + (index + 1));
                try {
                    loaded = loadImage(selected, articleId, job.getOwnerPersonId());
                } catch (Exception loadFailed) {
                    // недоступная картинка не должна ронять всю презентацию: слайд соберётся без неё
                    LOGGER.warn("Картинка для слайда {} не загрузилась: {}", index + 1, loadFailed.getMessage());
                }
                if (loaded == null) {
                    missingImages.add(index + 2); // номер слайда с учётом титульного
                }
            } else if (autoImages && "search".equals(image.path("mode").asText())
                    && !image.path("query").asText("").isBlank()) {
                context.progress("Подбираю картинку для слайда " + (index + 1));
                loaded = findImage(image.path("query").asText(), usedImages);
            }
            if (loaded != null) {
                images.put(index, loaded);
            }
            index++;
        }

        context.progress("Собираю презентацию");
        boolean withPdf = input.path("withPdf").asBoolean(true);
        PptxPresentationBuilder.Result built = PptxPresentationBuilder.build(outline, images, withPdf);
        String baseName = "Презентация — " + safeFileName(outline.path("title").asText("статья"));
        ArticleMaterial pptx = articleMaterialService.saveGenerated(articleId, baseName + ".pptx", PPTX_TYPE, built.pptx());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("materialId", pptx.getId());
        result.put("fileName", pptx.getFileName());
        result.put("slides", built.slideCount());
        if (!missingImages.isEmpty()) {
            result.put("missingImageSlides", missingImages);
        }
        if (built.pdf() != null) {
            ArticleMaterial pdf = articleMaterialService.saveGenerated(articleId, baseName + ".pdf", "application/pdf", built.pdf());
            result.put("pdfMaterialId", pdf.getId());
            result.put("pdfFileName", pdf.getFileName());
        }
        return result;
    }

    /** Сколько кандидатов скачивать для оценки моделью: больше — дольше сборка, а лучшие обычно в начале выдачи. */
    static final int RANKED_CANDIDATES = 8;
    /**
     * Пороги подбора картинки, подобраны на оценках при сборке демо-статей. Сама оценка CLIP (косинус картинки
     * и английского запроса) отделяет плохо: мусор из выдачи получал 0,233–0,246 («Rakonto 01», «125», дверь
     * с номером «101», тестовый SVG W3C на «group by» — 0,267), подходящие — 0,20–0,26. Надёжнее подтверждение
     * названием файла: чем больше слов запроса в названии, тем ниже нужная оценка.
     */
    static final double FULL_TITLE_SCORE = 0.19;
    static final double HALF_TITLE_SCORE = 0.24;
    static final double NO_TITLE_SCORE = 0.28;
    /** Укороченный запрос теряет слово темы («first response» вместо «… customer support» — аптечка, 0,199). */
    static final double STRICT_TITLE_SCORE = 0.215;
    static final double TITLE_MATCH_BONUS = 0.04;

    /** Итоговая оценка картинки (для выбора лучшей) или -1, если она не проходит порог. */
    static double imageScore(double clip, double titleMatch) {
        return imageScore(clip, titleMatch, 2, false);
    }

    /**
     * @param queryWords значимых слов в запросе: совпадение одного слова («CSAT») — слабое подтверждение
     * @param strict     запасной укороченный запрос — картинка берётся только с полным совпадением названия
     */
    static double imageScore(double clip, double titleMatch, int queryWords, boolean strict) {
        boolean full = titleMatch >= 0.99 && queryWords >= 2;
        if (strict && !full) {
            return -1;
        }
        double required = strict ? STRICT_TITLE_SCORE : full ? FULL_TITLE_SCORE : titleMatch >= 0.5 ? HALF_TITLE_SCORE : NO_TITLE_SCORE;
        return clip >= required ? clip + TITLE_MATCH_BONUS * titleMatch : -1;
    }

    /**
     * Картинка для слайда. Если в local-ai есть модель подбора картинок (CLIP), она смотрит на сами
     * кандидаты и выбирает лучший; без модели — первый, в названии которого есть запрос целиком.
     * При любой неудаче слайд остаётся без картинки.
     */
    private PptxPresentationBuilder.SlideImage findImage(String query, java.util.Set<String> usedImages) {
        boolean ranker = localAiClient.isConfigured() && localAiClient.isModelReady("images");
        List<String> attempts = queryAttempts(query);
        for (String attempt : attempts) {
            PptxPresentationBuilder.SlideImage image = findImage(attempt, usedImages, ranker, attempt != attempts.get(0));
            if (image != null) {
                return image;
            }
        }
        return null;
    }

    /** Запрос и, если он длинный, его первые два слова: «check email in 30 seconds» → «check email». */
    static List<String> queryAttempts(String query) {
        String[] words = query.trim().split("\\s+");
        if (words.length <= 2) {
            return List.of(query.trim());
        }
        return List.of(query.trim(), words[0] + " " + words[1]);
    }

    private PptxPresentationBuilder.SlideImage findImage(String query, java.util.Set<String> usedImages, boolean ranker,
                                                         boolean strict) {
        List<ImageSearchService.FoundImage> found;
        try {
            found = imageSearchService.search(query, 12).images().stream()
                    .filter(candidate -> !usedImages.contains(candidate.imageUrl()))
                    .toList();
        } catch (RuntimeException searchFailed) {
            LOGGER.info("Картинка для запроса «{}» не найдена: {}", query, searchFailed.getMessage());
            return null;
        }
        if (ranker) {
            try {
                return remember(rankedImage(query, found, strict), usedImages);
            } catch (RuntimeException rankFailed) {
                LOGGER.info("Подбор картинок моделью не удался, беру по названию: {}", rankFailed.getMessage());
            }
        }
        for (ImageSearchService.FoundImage candidate : found) {
            if (!ImageSearchService.matchesQuery(candidate, query)) {
                continue; // на абстрактные запросы банки находят случайные фото — такие не берём
            }
            try {
                RemoteImageFetcher.Image image = imageFetcher.fetch(candidate.imageUrl());
                usedImages.add(candidate.imageUrl());
                return new PptxPresentationBuilder.SlideImage(image.content(), candidate.attribution());
            } catch (RuntimeException fetchFailed) {
                LOGGER.info("Не удалось скачать {}: {}", candidate.imageUrl(), fetchFailed.getMessage());
            }
        }
        return null;
    }

    private record Ranked(PptxPresentationBuilder.SlideImage image, String url) {
    }

    private static PptxPresentationBuilder.SlideImage remember(Ranked ranked, java.util.Set<String> usedImages) {
        if (ranked == null) {
            return null;
        }
        usedImages.add(ranked.url());
        return ranked.image();
    }

    private Ranked rankedImage(String query, List<ImageSearchService.FoundImage> found, boolean strict) {
        List<ImageSearchService.FoundImage> candidates = new ArrayList<>();
        List<byte[]> images = new ArrayList<>();
        for (ImageSearchService.FoundImage candidate : found) {
            if (images.size() >= RANKED_CANDIDATES) {
                break;
            }
            try {
                images.add(imageFetcher.fetch(candidate.imageUrl()).content());
                candidates.add(candidate);
            } catch (RuntimeException fetchFailed) {
                LOGGER.info("Не удалось скачать {}: {}", candidate.imageUrl(), fetchFailed.getMessage());
            }
        }
        if (images.isEmpty()) {
            return null;
        }
        // CLIP обучалась на английских подписях: сравниваем с английским запросом, а не с русским текстом слайда
        List<Double> scores = localAiClient.rankImages(List.of(query, "a photo of " + query), images);
        int best = -1;
        double bestScore = 0;
        for (int i = 0; i < scores.size(); i++) {
            if (scores.get(i) == null) {
                continue;
            }
            double score = imageScore(scores.get(i), ImageSearchService.titleMatch(candidates.get(i), query),
                    ImageSearchService.significantWords(query), strict);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        if (best < 0) {
            LOGGER.info("Для запроса «{}» ни одна картинка не прошла порог модели", query);
            return null;
        }
        LOGGER.info("Картинка для «{}»: {} (оценка {})", query, candidates.get(best).title(),
                String.format(java.util.Locale.ROOT, "%.3f", bestScore));
        return new Ranked(new PptxPresentationBuilder.SlideImage(images.get(best), candidates.get(best).attribution()),
                candidates.get(best).imageUrl());
    }

    private PptxPresentationBuilder.SlideImage loadImage(JsonNode selected, Integer articleId, Integer ownerPersonId) throws Exception {
        String kind = selected.path("kind").asText("");
        switch (kind) {
            case "search" -> {
                RemoteImageFetcher.Image image = imageFetcher.fetch(selected.path("url").asText(""));
                return new PptxPresentationBuilder.SlideImage(image.content(), attribution(selected));
            }
            case "generated" -> {
                AiJob imageJob = jobService.get(selected.path("jobId").asLong());
                if (!AiJobType.IMAGE_GENERATION.equals(imageJob.getType())
                        || imageJob.getStatus() != AiJobStatus.DONE
                        || !Objects.equals(imageJob.getOwnerPersonId(), ownerPersonId)) {
                    return null;
                }
                JsonNode result = jobService.readResult(imageJob);
                if (result == null || !result.hasNonNull("path")) {
                    return null;
                }
                return new PptxPresentationBuilder.SlideImage(
                        Files.readAllBytes(fileStorage.resolve(result.path("path").asText())),
                        "сгенерировано ИИ"
                );
            }
            case "material" -> {
                ArticleMaterialService.StoredArticleMaterial stored =
                        articleMaterialService.load(articleId, selected.path("materialId").asInt());
                String type = stored.material().getContentType() == null ? "" : stored.material().getContentType();
                String name = stored.material().getFileName().toLowerCase(java.util.Locale.ROOT);
                boolean image = type.startsWith("image/") || name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
                return image
                        ? new PptxPresentationBuilder.SlideImage(Files.readAllBytes(stored.path()), null)
                        : null;
            }
            default -> {
                return null;
            }
        }
    }

    static String attribution(JsonNode selected) {
        return new ImageSearchService.FoundImage(
                selected.path("source").asText(""),
                selected.path("title").asText(""),
                selected.path("url").asText(""),
                selected.path("author").asText(""),
                selected.path("license").asText(""),
                selected.path("licenseUrl").asText(""),
                selected.path("pageUrl").asText("")
        ).attribution();
    }

    static String safeFileName(String value) {
        String cleaned = value.replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) {
            return "статья";
        }
        return cleaned.length() > 80 ? cleaned.substring(0, 80).trim() : cleaned;
    }
}
