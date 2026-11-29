package org.santayn.skillcheck.service.ai;

import org.santayn.skillcheck.models.ai.AiEngine;
import org.santayn.skillcheck.repository.AiJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Расход ИИ за текущий месяц и месячный лимит токенов. */
@Service
public class AiUsageService {

    private final AiProperties properties;
    private final AiJobRepository jobRepository;

    public AiUsageService(AiProperties properties, AiJobRepository jobRepository) {
        this.properties = properties;
        this.jobRepository = jobRepository;
    }

    @Transactional(readOnly = true)
    public Usage currentMonth() {
        Instant since = startOfMonth();
        return new Usage(
                jobRepository.sumApiTokensSince(since),
                properties.getMonthlyTokenLimit(),
                jobRepository.sumOcrPagesSince(since),
                jobRepository.sumImagesSince(since)
        );
    }

    /** Ограничивает только внешний API; собственная языковая модель не зависит от его бюджета. */
    @Transactional(readOnly = true)
    public void requireTokenBudget() {
        if (AiEngine.LOCAL.equals(properties.textEngine())) {
            return;
        }
        long limit = properties.getMonthlyTokenLimit();
        if (limit <= 0) {
            return;
        }
        long used = jobRepository.sumApiTokensSince(startOfMonth());
        if (used >= limit) {
            throw new AiUnavailableException(
                    "Исчерпан месячный лимит ИИ (" + limit + " токенов). Его задаёт администратор: APP_AI_MONTHLY_TOKEN_LIMIT."
            );
        }
    }

    static Instant startOfMonth() {
        return LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    public record Usage(long tokens, long tokenLimit, long ocrPages, long imagesGenerated) {
    }
}
