package org.santayn.skillcheck.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Поиск картинок со свободными лицензиями для слайдов: Wikimedia Commons и Openverse.
 * Автор и лицензия возвращаются вместе с картинкой — они попадают в заметки слайда.
 */
@Service
public class ImageSearchService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageSearchService.class);
    private static final Duration PRIMARY_TIMEOUT = Duration.ofSeconds(6);
    private static final Duration SECONDARY_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration SECONDARY_GRACE = Duration.ofMillis(2500);
    private static final Duration SOURCE_COOLDOWN = Duration.ofMinutes(5);
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final int CACHE_SIZE = 200;

    private final Map<String, CachedSearch> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedSearch> eldest) {
                    return size() > CACHE_SIZE;
                }
            }
    );
    private volatile Instant openverseSkipUntil = Instant.EPOCH;

    private final AiProperties properties;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public ImageSearchService(AiProperties properties, HttpClient aiHttpClient, ObjectMapper objectMapper) {
        this.properties = properties;
        this.httpClient = aiHttpClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Похожа ли находка на то, что искали: в запросе не меньше двух значимых слов и все они есть
     * в названии файла (сравнение по первым 5 буквам, чтобы «diagrams» совпадало с «diagram»).
     * Совпадения половины слов мало: на «actions after clicking link» находилось фото модели
     * («Linkedin … click»). Нужна для автоподбора — при ручном выборе наставник видит все находки.
     */
    public static boolean matchesQuery(FoundImage image, String query) {
        String title = image.title() == null ? "" : image.title().toLowerCase(java.util.Locale.ROOT);
        List<String> stems = new ArrayList<>();
        for (String word : query.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (word.length() >= 4 && !STOP_WORDS.contains(word)) {
                stems.add(java.util.regex.Pattern.quote(word.substring(0, Math.min(word.length(), 5))));
            }
        }
        if (stems.size() < 2) {
            return false;
        }
        // Слова запроса должны стоять в названии рядом и по порядку, как фраза: иначе на «table join»
        // находится старинный стол «Table with joined legs».
        String phrase = "(?<![\\p{L}\\p{N}])" + String.join("[\\p{L}\\p{N}]*[^\\p{L}\\p{N}]+", stems);
        return java.util.regex.Pattern.compile(phrase).matcher(title).find();
    }

    /** Доля значимых слов запроса, которые есть в названии файла (0..1) — подсказка в дополнение к модели CLIP. */
    public static double titleMatch(FoundImage image, String query) {
        String title = image.title() == null ? "" : image.title().toLowerCase(java.util.Locale.ROOT);
        if (title.split("[^\\p{L}\\p{N}]+").length > MAX_TITLE_WORDS) {
            // в длинном описании («Karoonda in the Murray Mallee… Changed monthly. New Years…») слова
            // запроса встречаются случайно — такое совпадение не в счёт
            return 0;
        }
        int words = 0;
        int matched = 0;
        for (String word : query.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (word.length() >= 4 && !STOP_WORDS.contains(word)) {
                words++;
                if (title.contains(word.substring(0, Math.min(word.length(), 5)))) {
                    matched++;
                }
            }
        }
        return words == 0 ? 0 : (double) matched / words;
    }

    static final int MAX_TITLE_WORDS = 12;

    /** Служебные файлы Commons — тестовые наборы W3C и т. п.: по названию подходят к любому запросу, но это не иллюстрации. */
    static boolean isTechnicalFile(FoundImage image) {
        String title = image.title() == null ? "" : image.title().toLowerCase(java.util.Locale.ROOT);
        return title.contains("testsuite") || title.contains("test suite") || title.startsWith("w3c svg");
    }

    /** Значимых слов в запросе — тех же, что сверяет titleMatch. */
    public static int significantWords(String query) {
        int words = 0;
        for (String word : query.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (word.length() >= 4 && !STOP_WORDS.contains(word)) {
                words++;
            }
        }
        return words;
    }

    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of(
            "with", "from", "into", "that", "this", "their", "about", "using", "used", "based", "image", "photo",
            "after", "before", "what", "when", "explanation", "concept", "example", "examples", "types",
            "methods", "overview", "basics", "process", "actions", "illustration");

    public boolean isAvailable() {
        return properties.getImages().isSearchEnabled();
    }

    /**
     * Wikimedia — основной источник (отвечает за секунду), Openverse — дополнительный: после ответа
     * Wikimedia ему даётся не больше пары секунд. Не ответивший Openverse пропускается следующие
     * 5 минут, чтобы каждый поиск не ждал таймаута. Полные ответы кэшируются на 15 минут.
     */
    public SearchResult search(String query, int limit) {
        if (!isAvailable()) {
            throw new AiUnavailableException("Поиск картинок выключен.");
        }
        String normalized = AiText.trimToNull(query);
        if (normalized == null) {
            throw new IllegalArgumentException("Введите, что искать.");
        }
        int perSource = Math.max(2, Math.min(12, limit) / 2);
        String cacheKey = normalized.toLowerCase(java.util.Locale.ROOT) + "|" + perSource;
        CachedSearch cached = cache.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return cached.result();
        }

        long startedAt = System.nanoTime();
        boolean askOpenverse = Instant.now().isAfter(openverseSkipUntil);
        CompletableFuture<Outcome> wikimedia = CompletableFuture
                .supplyAsync(() -> outcome(() -> wikimedia(normalized, perSource)));
        CompletableFuture<Outcome> openverse = askOpenverse
                ? CompletableFuture.supplyAsync(() -> outcome(() -> openverse(normalized, perSource)))
                : CompletableFuture.completedFuture(Outcome.FAILED);

        Outcome wikimediaOutcome = wikimedia
                .completeOnTimeout(Outcome.FAILED, PRIMARY_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                .join();
        long elapsedMs = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
        // Wikimedia ничего не дал — ждём Openverse дольше, иначе только короткую «доборку».
        long waitMs = wikimediaOutcome.images().isEmpty()
                ? SECONDARY_TIMEOUT.toMillis() - elapsedMs
                : SECONDARY_GRACE.toMillis();
        Outcome openverseOutcome = openverse
                .completeOnTimeout(Outcome.FAILED, Math.max(0, waitMs), TimeUnit.MILLISECONDS)
                .join();
        if (askOpenverse && !openverseOutcome.ok()) {
            openverseSkipUntil = Instant.now().plus(SOURCE_COOLDOWN);
            LOGGER.info("Openverse did not answer in time; skipping it for {} min.", SOURCE_COOLDOWN.toMinutes());
        }

        List<FoundImage> images = new ArrayList<>(wikimediaOutcome.images());
        images.addAll(openverseOutcome.images());
        images.removeIf(ImageSearchService::isTechnicalFile);
        List<String> unavailable = new ArrayList<>();
        if (!wikimediaOutcome.ok()) {
            unavailable.add("wikimedia");
        }
        if (!openverseOutcome.ok()) {
            unavailable.add("openverse");
        }
        SearchResult result = new SearchResult(List.copyOf(images), List.copyOf(unavailable));
        if (unavailable.isEmpty()) {
            cache.put(cacheKey, new CachedSearch(result, Instant.now().plus(CACHE_TTL)));
        }
        return result;
    }

    List<FoundImage> wikimedia(String query, int limit) throws Exception {
        String url = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search"
                + "&gsrnamespace=6&gsrlimit=" + limit
                // drawing — схемы и диаграммы в SVG: для технических тем это самые подходящие находки
                + "&gsrsearch=" + encode(query + " filetype:bitmap|drawing")
                + "&prop=imageinfo&iiprop=url%7Cextmetadata%7Cmime&iiurlwidth=1280"
                + "&iiextmetadatafilter=Artist%7CLicenseShortName%7CLicenseUrl";
        JsonNode pages = get(url).path("query").path("pages");
        List<FoundImage> images = new ArrayList<>();
        pages.forEach(page -> {
            JsonNode info = page.path("imageinfo").path(0);
            String mime = info.path("mime").asText("");
            String imageUrl = info.path("thumburl").asText(info.path("url").asText(""));
            // SVG берётся только как PNG-миниатюра, которую рендерит сама Wikimedia
            boolean svgThumbnail = mime.equals("image/svg+xml") && info.hasNonNull("thumburl");
            if (!(mime.equals("image/jpeg") || mime.equals("image/png") || svgThumbnail)
                    || !RemoteImageFetcher.isAllowed(imageUrl)) {
                return;
            }
            JsonNode metadata = info.path("extmetadata");
            images.add(new FoundImage(
                    "wikimedia",
                    page.path("title").asText("").replaceFirst("^File:", ""),
                    imageUrl,
                    stripHtml(metadata.path("Artist").path("value").asText("")),
                    metadata.path("LicenseShortName").path("value").asText(""),
                    metadata.path("LicenseUrl").path("value").asText(""),
                    info.path("descriptionurl").asText("")
            ));
        });
        return images;
    }

    List<FoundImage> openverse(String query, int limit) throws Exception {
        String url = "https://api.openverse.org/v1/images/?page_size=" + limit + "&q=" + encode(query);
        List<FoundImage> images = new ArrayList<>();
        for (JsonNode item : get(url).path("results")) {
            String thumbnail = item.path("thumbnail").asText("");
            if (!RemoteImageFetcher.isAllowed(thumbnail)) {
                continue;
            }
            String license = (item.path("license").asText("") + " " + item.path("license_version").asText("")).trim();
            images.add(new FoundImage(
                    "openverse",
                    item.path("title").asText(""),
                    thumbnail,
                    item.path("creator").asText(""),
                    license.toUpperCase(java.util.Locale.ROOT),
                    item.path("license_url").asText(""),
                    item.path("foreign_landing_url").asText("")
            ));
        }
        return images;
    }

    private JsonNode get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", RemoteImageFetcher.USER_AGENT)
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("Image search returned " + response.statusCode());
        }
        return objectMapper.readTree(response.body());
    }

    private static Outcome outcome(SearchCall call) {
        try {
            return new Outcome(call.run(), true);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return Outcome.FAILED;
        } catch (Exception error) {
            // Один банк недоступен — показываем результаты другого.
            LOGGER.info("Image search source failed: {}", error.getMessage());
            return Outcome.FAILED;
        }
    }

    private record Outcome(List<FoundImage> images, boolean ok) {
        static final Outcome FAILED = new Outcome(List.of(), false);
    }

    private record CachedSearch(SearchResult result, Instant expiresAt) {
    }

    /** unavailableSources — банки, которые не ответили: интерфейс говорит об этом, а не «ничего не найдено». */
    public record SearchResult(List<FoundImage> images, List<String> unavailableSources) {
    }

    static String stripHtml(String value) {
        return value == null ? "" : value.replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    @FunctionalInterface
    private interface SearchCall {
        List<FoundImage> run() throws Exception;
    }

    /** imageUrl — адрес картинки на разрешённом хосте; превью и сборка презентации берут её отсюда. */
    public record FoundImage(String source,
                             String title,
                             String imageUrl,
                             String author,
                             String license,
                             String licenseUrl,
                             String pageUrl) {
        public String attribution() {
            StringBuilder builder = new StringBuilder();
            if (title != null && !title.isBlank()) {
                builder.append(title);
            }
            if (author != null && !author.isBlank()) {
                builder.append(builder.isEmpty() ? "" : " — ").append(author);
            }
            if (license != null && !license.isBlank()) {
                builder.append(builder.isEmpty() ? "" : ", ").append(license);
            }
            if (pageUrl != null && !pageUrl.isBlank()) {
                builder.append(builder.isEmpty() ? "" : ". ").append(pageUrl);
            }
            return builder.toString();
        }
    }
}
