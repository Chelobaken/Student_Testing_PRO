package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.question.SelectedOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SelectedOptionRepository extends JpaRepository<SelectedOption, Long> {

    List<SelectedOption> findByQuestionResponseId(Long questionResponseId);

    void deleteByQuestionResponseIdIn(List<Long> questionResponseIds);
}
