package org.santayn.skillcheck.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ArticleSlideBuilderTests {

    private final ObjectMapper json = new ObjectMapper();

    private static String article(String key) throws Exception {
        String body = new ClassPathResource("seed/articles/" + key + ".md").getContentAsString(StandardCharsets.UTF_8);
        return "## Описание\nКраткое описание статьи.\n\n## Текст статьи\n" + body;
    }

    @Test
    void halfModeKeepsAtLeastHalfOfEveryDemoArticle() throws Exception {
        for (String key : List.of("infosec-phishing", "infosec-passwords", "sql-select", "sql-aggregation",
                "service-standards", "service-metrics")) {
            String source = article(key);
            ObjectNode half = ArticleSlideBuilder.build(json, "Статья", source, false);
            ObjectNode full = ArticleSlideBuilder.build(json, "Статья", source, true);

            assertThat(ArticleSlideBuilder.coverage(source, half)).as(key + " половина").isGreaterThanOrEqualTo(0.5);
            assertThat(ArticleSlideBuilder.coverage(source, full)).as(key + " весь текст").isGreaterThanOrEqualTo(0.85);
            assertThat(full.path("slides").size()).as(key).isGreaterThanOrEqualTo(half.path("slides").size());
            full.path("slides").forEach(slide -> assertThat(text(slide).length()).as(key + " объём слайда")
                    .isLessThanOrEqualTo(ArticleSlideBuilder.MAX_CHARS + ArticleSlideBuilder.MAX_BULLET));
        }
    }

    @Test
    void sectionsListsTablesAndStepsBecomeMatchingSlides() throws Exception {
        String source = article("service-metrics") + "\n\n" + """
                ## Работа с возражениями

                1. Выслушать клиента.
                2. Признать чувства.
                3. Предложить решение.
                """;

        ObjectNode outline = ArticleSlideBuilder.build(json, "Метрики", source, false);

        assertThat(outline.path("subtitle").asText()).isEqualTo("Краткое описание статьи.");
        assertThat(layouts(outline)).contains("bullets", "table", "process");
        JsonNode table = find(outline, "table");
        assertThat(table.path("title").asText()).isEqualTo("Основные метрики");
        assertThat(table.path("table").path("columns").get(0).asText()).isEqualTo("Метрика");
        assertThat(table.path("table").path("rows")).hasSize(4);
        JsonNode process = find(outline, "process");
        assertThat(process.path("steps").get(2).asText()).isEqualTo("Предложить решение.");
        assertThat(titles(outline)).contains("NPS — индекс лояльности");
    }

    @Test
    void halfModeMovesTheFullParagraphIntoSpeakerNotes() {
        String source = "## Текст статьи\n## Раздел\n"
                + "Первое предложение раздела. Второе предложение раздела. Третье предложение. Четвёртое предложение.\n";

        ObjectNode outline = ArticleSlideBuilder.build(json, "Статья", source, false);

        JsonNode slide = outline.path("slides").get(0);
        assertThat(slide.path("bullets").get(0).asText()).isEqualTo("Первое предложение раздела. Второе предложение раздела.");
        assertThat(slide.path("notes").asText()).contains("Четвёртое предложение.");
    }

    @Test
    void longSectionContinuesOnTheNextSlide() {
        StringBuilder source = new StringBuilder("## Текст статьи\n## Длинный раздел\n");
        for (int i = 1; i <= 9; i++) {
            source.append("- Пункт номер ").append(i).append(" с поясняющим текстом\n");
        }

        ObjectNode outline = ArticleSlideBuilder.build(json, "Статья", source.toString(), true);

        assertThat(titles(outline)).containsExactly("Длинный раздел", "Длинный раздел (продолжение)");
        assertThat(outline.path("slides").get(0).path("bullets")).hasSize(ArticleSlideBuilder.MAX_ITEMS);
    }

    @Test
    void plainTextFromDocxGetsHeadingsFromShortStandaloneLines() {
        String source = """
                ## Файл «Регламент.docx»
                Порядок работы с обращениями

                Каждое обращение регистрируется в системе. Специалист отвечает в течение часа.

                Эскалация

                Сложные вопросы передаются старшему специалисту.
                """;

        ObjectNode outline = ArticleSlideBuilder.build(json, "Регламент", source, true);

        assertThat(titles(outline)).containsExactly("Порядок работы с обращениями", "Эскалация");
        assertThat(outline.path("slides").get(1).path("bullets").get(0).asText())
                .isEqualTo("Сложные вопросы передаются старшему специалисту.");
    }

    @Test
    void shortLeadBeforeTableBecomesItsCaptionInsteadOfASeparateSlide() {
        String source = """
                ## Текст статьи
                ## Требования к паролю
                Длина важнее сложности.

                | Хорошо | Плохо |
                |---|---|
                | 12 символов | 8 символов |
                | Фраза | Дата рождения |

                ## Если пароль украден
                1. Смените пароль.
                2. Завершите сеансы.
                3. Сообщите в службу безопасности.

                Регулярная смена пароля менее полезна, чем 2FA.
                """;

        ObjectNode outline = ArticleSlideBuilder.build(json, "Пароли", source, true);

        assertThat(titles(outline)).containsExactly("Требования к паролю", "Если пароль украден");
        assertThat(outline.path("slides").get(0).path("bullets").get(0).asText()).isEqualTo("Длина важнее сложности.");
        assertThat(outline.path("slides").get(1).path("bullets").get(0).asText())
                .isEqualTo("Регулярная смена пароля менее полезна, чем 2FA.");
    }

    @Test
    void shortCodeExampleStaysOnTheSlideAndLongOneGoesToNotes() {
        String longCode = "SELECT 1;\n".repeat(14);
        String source = "## Текст статьи\n## Вычисляемые столбцы\n"
                + "В SELECT можно вычислять новые значения и давать им имена через AS:\n\n"
                + "```sql\nSELECT name, price * 0.9 AS discounted\nFROM products;\n```\n\n"
                + "## Длинный пример\nПолный скрипт:\n\n```sql\n" + longCode + "```\n";

        ObjectNode outline = ArticleSlideBuilder.build(json, "SQL", source, true);

        JsonNode first = outline.path("slides").get(0);
        assertThat(first.path("bullets").get(0).asText()).endsWith("через AS:");
        assertThat(first.path("code").asText()).contains("price * 0.9 AS discounted");
        JsonNode second = outline.path("slides").get(1);
        assertThat(second.path("code").asText()).isEmpty();
        assertThat(second.path("notes").asText()).contains("SELECT 1;");
    }

    @Test
    void bulletsAreSpreadEvenlyWithoutAOneLineContinuation() {
        List<String> bullets = List.of("а".repeat(150), "б".repeat(150), "в".repeat(100), "г".repeat(40));

        List<List<String>> pages = ArticleSlideBuilder.paginate(bullets);

        assertThat(pages).hasSize(2);
        assertThat(pages.get(1)).hasSizeGreaterThan(1);
    }

    private static String text(JsonNode slide) {
        StringBuilder text = new StringBuilder();
        slide.path("bullets").forEach(item -> text.append(item.asText()));
        slide.path("steps").forEach(item -> text.append(item.asText()));
        return text.toString();
    }

    private static List<String> layouts(JsonNode outline) {
        List<String> values = new ArrayList<>();
        outline.path("slides").forEach(slide -> values.add(slide.path("layout").asText()));
        return values;
    }

    private static List<String> titles(JsonNode outline) {
        List<String> values = new ArrayList<>();
        outline.path("slides").forEach(slide -> values.add(slide.path("title").asText()));
        return values;
    }

    private static JsonNode find(JsonNode outline, String layout) {
        for (JsonNode slide : outline.path("slides")) {
            if (layout.equals(slide.path("layout").asText())) {
                return slide;
            }
        }
        throw new AssertionError("нет слайда " + layout);
    }
}
