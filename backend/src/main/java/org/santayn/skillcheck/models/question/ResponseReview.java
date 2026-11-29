package org.santayn.skillcheck.models.question;

/** Состояния проверки ответа и источники оценки. */
public final class ResponseReview {

    /** Проверка не нужна: ответ оценён правилами окончательно. */
    public static final int NONE = 0;
    /** Ответ в очереди на проверку ИИ, баллы пока предварительные. */
    public static final int AI_PENDING = 1;
    /** Нужна проверка наставника: ИИ не уверен, недоступен или ответ подозрительный. */
    public static final int NEEDS_MENTOR = 2;
    /** ИИ оценил уверенно, наставник может пересмотреть. */
    public static final int AI_GRADED = 3;
    /** Оценку поставил или подтвердил наставник. */
    public static final int MENTOR_CONFIRMED = 4;

    public static final int GRADED_BY_AUTO = 1;
    public static final int GRADED_BY_AI = 2;
    public static final int GRADED_BY_MENTOR = 3;

    private ResponseReview() {
    }

    public static String name(int status) {
        return switch (status) {
            case AI_PENDING -> "ai_pending";
            case NEEDS_MENTOR -> "needs_mentor";
            case AI_GRADED -> "ai_graded";
            case MENTOR_CONFIRMED -> "mentor_confirmed";
            default -> "none";
        };
    }

    public static String gradedByName(Integer gradedBy) {
        if (gradedBy == null) {
            return null;
        }
        return switch (gradedBy) {
            case GRADED_BY_AI -> "ai";
            case GRADED_BY_MENTOR -> "mentor";
            default -> "auto";
        };
    }
}
