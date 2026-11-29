package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.question.QuestionOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionOptionRepository extends JpaRepository<QuestionOption, Long> {

    List<QuestionOption> findByAssessmentQuestionIdOrderByOrdinalAsc(Long assessmentQuestionId);

    void deleteByAssessmentQuestionIdIn(List<Long> assessmentQuestionIds);

    boolean existsByAssessmentQuestionIdAndOrdinal(Long assessmentQuestionId, int ordinal);

    boolean existsByAssessmentQuestionIdAndOrdinalAndIdNot(Long assessmentQuestionId, int ordinal, Long id);
}
