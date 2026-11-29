package org.santayn.skillcheck.service;

import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;

/** Пересчёт итогового балла попытки после поздней оценки ответа (ИИ или наставником). */
@Service
public class AttemptScoreService {

    private static final int ATTEMPT_COMPLETED = 2;

    private final AssessmentAttemptRepository attemptRepository;
    private final QuestionResponseRepository responseRepository;

    public AttemptScoreService(AssessmentAttemptRepository attemptRepository, QuestionResponseRepository responseRepository) {
        this.attemptRepository = attemptRepository;
        this.responseRepository = responseRepository;
    }

    @Transactional
    public void recalculateIfCompleted(Integer attemptId) {
        attemptRepository.findById(attemptId)
                .filter(attempt -> attempt.getStatus() == ATTEMPT_COMPLETED)
                .ifPresent(attempt -> {
                    responseRepository.flush();
                    attempt.setScore(responseRepository.findByAssessmentAttemptId(attemptId)
                            .stream()
                            .map(QuestionResponse::getAwardedPoints)
                            .filter(Objects::nonNull)
                            .reduce(BigDecimal.ZERO, BigDecimal::add));
                });
    }
}
