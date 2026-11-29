package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.course.CourseTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CourseTemplateRepository extends JpaRepository<CourseTemplate, Integer> {

    List<CourseTemplate> findBySkillId(Integer skillId);

    boolean existsBySkillIdAndName(Integer skillId, String name);

    boolean existsBySkillIdAndNameAndIdNot(Integer skillId, String name, Integer id);

    @Query("""
            select template
            from CourseTemplate template
            where (:skillId is null or template.skillId = :skillId)
              and (:authorPersonId is null or template.authorPersonId = :authorPersonId)
              and (:publicOnly = false or template.publicVisible = true)
            """)
    List<CourseTemplate> findByFilters(@Param("skillId") Integer skillId,
                                       @Param("authorPersonId") Integer authorPersonId,
                                       @Param("publicOnly") boolean publicOnly);
}
