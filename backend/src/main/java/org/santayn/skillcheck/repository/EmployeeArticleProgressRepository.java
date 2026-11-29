package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.article.EmployeeArticleProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeArticleProgressRepository extends JpaRepository<EmployeeArticleProgress, Integer> {

    List<EmployeeArticleProgress> findByMentoringAssignmentEnrollmentId(Integer mentoringAssignmentEnrollmentId);

    List<EmployeeArticleProgress> findByArticleAssignmentId(Integer articleAssignmentId);

    Optional<EmployeeArticleProgress> findByArticleAssignmentIdAndMentoringAssignmentEnrollmentId(
            Integer articleAssignmentId,
            Integer mentoringAssignmentEnrollmentId
    );

    void deleteByArticleAssignmentIdIn(Collection<Integer> articleAssignmentIds);
}
