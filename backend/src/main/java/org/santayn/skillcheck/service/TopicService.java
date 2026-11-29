package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TopicService {

    private final TopicRepository topicRepository;
    private final SkillRepository skillRepository;
    private final ArticleRepository articleRepository;
    private final SkillMembershipRepository skillMembershipRepository;

    @Transactional(readOnly = true)
    public List<Topic> findAll(Integer skillId, Integer courseArticleId, Integer skillMembershipId) {
        if (skillMembershipId != null) {
            SkillMembership membership = requireSkillMembership(skillMembershipId);
            if (skillId != null && !skillId.equals(membership.getSkillId())) {
                throw new IllegalArgumentException("Skill membership " + skillMembershipId
                        + " does not belong to skill " + skillId + ".");
            }
            if (courseArticleId != null) {
                ArticlePlacement articlePlacement = requireArticlePlacement(courseArticleId);
                if (!membership.getSkillId().equals(articlePlacement.skillId())
                        || (articlePlacement.skillMembershipId() != null
                        && !skillMembershipId.equals(articlePlacement.skillMembershipId()))) {
                    throw new IllegalArgumentException("Article and skill membership filters do not match.");
                }
                return topicRepository.findByCourseArticleIdOrderByOrdinalAsc(courseArticleId);
            }
            return topicRepository.findBySkillMembershipIdOrderByOrdinalAsc(skillMembershipId);
        }
        if (courseArticleId != null) {
            ArticlePlacement articlePlacement = requireArticlePlacement(courseArticleId);
            if (skillId != null && !skillId.equals(articlePlacement.skillId())) {
                throw new IllegalArgumentException("Article " + courseArticleId
                        + " does not belong to skill " + skillId + ".");
            }
            return topicRepository.findByCourseArticleIdOrderByOrdinalAsc(courseArticleId);
        }
        if (skillId != null) {
            requireSkillExists(skillId);
            return topicRepository.findBySkillIdOrderByOrdinalAsc(skillId);
        }
        return topicRepository.findAllByOrderBySkillMembershipIdAscOrdinalAsc();
    }

    @Transactional(readOnly = true)
    public Topic get(Integer id) {
        return topicRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Topic not found: " + id));
    }

    @Transactional
    public Topic create(Integer skillId,
                        Integer courseArticleId,
                        Integer skillMembershipId,
                        int ordinal,
                        String name,
                        String description) {
        TopicPlacement placement = requireTopicPlacement(skillId, courseArticleId, skillMembershipId);
        int normalizedOrdinal = Math.max(1, ordinal);
        if (topicRepository.existsBySkillMembershipIdAndOrdinal(placement.skillMembershipId(), normalizedOrdinal)) {
            throw new AuthConflictException("Mentor topic ordinal already exists: "
                    + placement.skillMembershipId() + "/" + normalizedOrdinal);
        }

        Topic topic = new Topic();
        topic.setSkillId(placement.skillId());
        topic.setSkillMembershipId(placement.skillMembershipId());
        topic.setCourseArticleId(placement.courseArticleId());
        topic.setOrdinal(normalizedOrdinal);
        topic.setName(DepartmentService.requireText(name, "Name"));
        topic.setDescription(DepartmentService.trimToNull(description));
        return topicRepository.save(topic);
    }

    @Transactional
    public Topic update(Integer topicId,
                        Integer skillId,
                        Integer courseArticleId,
                        Integer skillMembershipId,
                        int ordinal,
                        String name,
                        String description) {
        Topic topic = get(topicId);
        TopicPlacement placement = requireTopicPlacement(skillId, courseArticleId, skillMembershipId);
        int normalizedOrdinal = Math.max(1, ordinal);
        if (topicRepository.existsBySkillMembershipIdAndOrdinalAndIdNot(placement.skillMembershipId(), normalizedOrdinal, topicId)) {
            throw new AuthConflictException("Mentor topic ordinal already exists: "
                    + placement.skillMembershipId() + "/" + normalizedOrdinal);
        }

        topic.setSkillId(placement.skillId());
        topic.setSkillMembershipId(placement.skillMembershipId());
        topic.setCourseArticleId(placement.courseArticleId());
        topic.setOrdinal(normalizedOrdinal);
        topic.setName(DepartmentService.requireText(name, "Name"));
        topic.setDescription(DepartmentService.trimToNull(description));
        return topic;
    }

    @Transactional
    public void delete(Integer topicId) {
        topicRepository.delete(get(topicId));
    }

    private TopicPlacement requireTopicPlacement(Integer skillId,
                                                 Integer courseArticleId,
                                                 Integer skillMembershipId) {
        if (skillMembershipId == null) {
            throw new IllegalArgumentException("SkillMembershipId is required.");
        }
        SkillMembership membership = requireSkillMembership(skillMembershipId);

        if (skillId != null && !skillId.equals(membership.getSkillId())) {
            throw new IllegalArgumentException("Skill membership " + skillMembershipId
                    + " does not belong to skill " + skillId + ".");
        }

        if (courseArticleId != null) {
            ArticlePlacement articlePlacement = requireArticlePlacement(courseArticleId);
            if (!articlePlacement.skillId().equals(membership.getSkillId())) {
                throw new IllegalArgumentException("Article " + courseArticleId
                        + " does not belong to skill membership " + skillMembershipId + ".");
            }
            if (articlePlacement.skillMembershipId() != null
                    && !articlePlacement.skillMembershipId().equals(skillMembershipId)) {
                throw new IllegalArgumentException("Article " + courseArticleId
                        + " belongs to another mentor skill membership.");
            }
        }

        requireSkillExists(membership.getSkillId());
        return new TopicPlacement(membership.getSkillId(), membership.getId(), courseArticleId);
    }

    private SkillMembership requireSkillMembership(Integer skillMembershipId) {
        return skillMembershipRepository.findById(skillMembershipId)
                .orElseThrow(() -> new IllegalArgumentException("Skill membership not found: " + skillMembershipId));
    }

    private ArticlePlacement requireArticlePlacement(Integer courseArticleId) {
        var article = articleRepository.findById(courseArticleId)
                .orElseThrow(() -> new IllegalArgumentException("Course article not found: " + courseArticleId));
        Integer articleSkillId = article.getSkillId();
        if (articleSkillId == null) {
            articleSkillId = articleRepository.findSkillIdByArticleId(courseArticleId)
                    .orElseThrow(() -> new IllegalArgumentException("Course article not found: " + courseArticleId));
        }
        return new ArticlePlacement(articleSkillId, article.getSkillMembershipId());
    }

    private void requireSkillExists(Integer skillId) {
        if (!skillRepository.existsById(skillId)) {
            throw new IllegalArgumentException("Skill not found: " + skillId);
        }
    }

    private record TopicPlacement(Integer skillId, Integer skillMembershipId, Integer courseArticleId) {
    }

    private record ArticlePlacement(Integer skillId, Integer skillMembershipId) {
    }
}
