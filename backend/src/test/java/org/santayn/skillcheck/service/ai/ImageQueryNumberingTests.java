package org.santayn.skillcheck.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Запросы картинок не должны съезжать на соседние слайды, если модель пропустила или добавила запрос. */
class ImageQueryNumberingTests {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void numberedObjectIsMatchedBySlideNumber() throws Exception {
        var queries = json.readTree("{\"2\": \"sql query\", \"1\": \"database table\"}");

        assertThat(PresentationOutlineService.queriesByNumber(queries, 3))
                .containsExactly("database table", "sql query", null);
    }

    @Test
    void plainListWithAWrongLengthIsNotUsed() throws Exception {
        var queries = json.readTree("[\"extra\", \"database table\", \"sql query\"]");

        assertThat(PresentationOutlineService.queriesByNumber(queries, 2)).containsExactly(null, null);
        assertThat(PresentationOutlineService.queriesByNumber(queries, 3)).containsExactly("extra", "database table", "sql query");
    }

    @Test
    void numberedItemsInAList() throws Exception {
        var queries = json.readTree("[{\"n\": 2, \"query\": \"sql query\"}]");

        assertThat(PresentationOutlineService.queriesByNumber(queries, 2)).containsExactly(null, "sql query");
    }

    @Test
    void russianWordsAreDroppedFromQueries() {
        assertThat(PresentationOutlineService.englishOnly("FRT и FCR")).isEqualTo("FRT FCR");
        assertThat(PresentationOutlineService.englishOnly("Скорость ответа")).isNull();
    }
}
