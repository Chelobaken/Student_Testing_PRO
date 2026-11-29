package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.assessment.Assessment;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface AssessmentRepository extends JpaRepository<Assessment, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select assessment from Assessment assessment where assessment.id = :id")
    Optional<Assessment> findByIdForUpdate(@Param("id") Integer id);

    @Query("""
            select distinct assessment
            from Assessment assessment
            join AssessmentQuestionSelectionRule rule
              on rule.assessmentId = assessment.id
            left join Topic topic
              on topic.id = rule.topicId
            left join Article article
              on article.id = rule.courseArticleId
            left join article.courseVersion version
            left join version.courseTemplate template
            where coalesce(topic.skillId, article.skillId, template.skillId) = :skillId
            """)
    List<Assessment> findBySkillId(@Param("skillId") Integer skillId);

    @Query("""
            select case when count(assessment) > 0 then true else false end
            from Assessment assessment
            join AssessmentQuestionSelectionRule rule
              on rule.assessmentId = assessment.id
            left join Topic topic
              on topic.id = rule.topicId
            left join Article article
              on article.id = rule.courseArticleId
            left join article.courseVersion version
            left join version.courseTemplate template
            where assessment.id = :assessmentId
              and coalesce(topic.skillId, article.skillId, template.skillId) = :skillId
            """)
    boolean existsInSkill(@Param("assessmentId") Integer assessmentId, @Param("skillId") Integer skillId);
}
