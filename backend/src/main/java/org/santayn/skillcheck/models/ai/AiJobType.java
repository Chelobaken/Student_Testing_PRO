package org.santayn.skillcheck.models.ai;

public final class AiJobType {

    /** Проверка свободного ответа сотрудника (targetId — id QuestionResponse). */
    public static final String TEXT_GRADING = "TEXT_GRADING";

    /** Подсказка критериев оценивания для вопроса (синхронный вызов). */
    public static final String CRITERIA_SUGGESTION = "CRITERIA_SUGGESTION";

    /** Распознавание скана статьи в Markdown. */
    public static final String ARTICLE_SCAN = "ARTICLE_SCAN";

    /** План презентации по статье (targetId — id статьи). */
    public static final String PRESENTATION_OUTLINE = "PRESENTATION_OUTLINE";

    /** Сборка PPTX/PDF по плану (targetId — id статьи). */
    public static final String PRESENTATION_BUILD = "PRESENTATION_BUILD";

    /** Генерация картинки для слайда. */
    public static final String IMAGE_GENERATION = "IMAGE_GENERATION";

    private AiJobType() {
    }
}
