package org.santayn.skillcheck.models.article;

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
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.assessment.Assessment;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`CourseArticles`")
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`SkillId`")
    private Integer skillId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Skill skill;

    @Column(name = "`SkillMembershipId`")
    private Integer skillMembershipId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillMembershipId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private SkillMembership skillMembership;

    @Column(name = "`CourseVersionId`")
    private Integer courseVersionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseVersionId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private CourseVersion courseVersion;

    @Column(name = "`Ordinal`", nullable = false)
    private int ordinal = 1;

    @Column(name = "`Title`", nullable = false, length = 200)
    private String title;

    @Column(name = "`Description`", length = 2000)
    private String description;

    @Column(name = "`ContentFolderKey`", nullable = false, length = 255)
    private String contentFolderKey;

    @Column(name = "`LinkedAssessmentId`")
    private Integer linkedAssessmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`LinkedAssessmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Assessment linkedAssessment;

    @Column(name = "`IsPublic`", nullable = false)
    private boolean publicVisible;

    /** Текст статьи в Markdown (заголовки, списки, таблицы). Может быть распознан со скана. */
    @Column(name = "`Body`", columnDefinition = "text")
    private String body;
}
