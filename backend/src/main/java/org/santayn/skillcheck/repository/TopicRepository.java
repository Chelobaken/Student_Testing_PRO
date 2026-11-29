package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.topic.Topic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TopicRepository extends JpaRepository<Topic, Integer> {

    List<Topic> findAllByOrderBySkillMembershipIdAscOrdinalAsc();

    List<Topic> findBySkillIdOrderByOrdinalAsc(Integer skillId);

    List<Topic> findBySkillMembershipIdOrderByOrdinalAsc(Integer skillMembershipId);

    List<Topic> findByCourseArticleIdOrderByOrdinalAsc(Integer courseArticleId);

    boolean existsBySkillMembershipIdAndOrdinal(Integer skillMembershipId, int ordinal);

    boolean existsBySkillMembershipIdAndOrdinalAndIdNot(Integer skillMembershipId, int ordinal, Integer id);
}
