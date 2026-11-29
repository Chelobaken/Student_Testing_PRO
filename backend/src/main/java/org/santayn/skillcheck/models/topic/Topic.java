package org.santayn.skillcheck.models.topic;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`ArticleTopics`")
public class Topic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`SkillId`", nullable = false)
    private Integer skillId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Skill skill;

    @Column(name = "`SkillMembershipId`")
    private Integer skillMembershipId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillMembershipId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private SkillMembership skillMembership;

    @Column(name = "`CourseArticleId`")
    private Integer courseArticleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseArticleId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Article courseArticle;

    @Column(name = "`Ordinal`", nullable = false)
    private int ordinal = 1;

    @Column(name = "`Name`", nullable = false, length = 200)
    private String name;

    @Column(name = "`Description`", length = 2000)
    private String description;
}
