package org.santayn.skillcheck.models.assessment;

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
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`AssessmentAssignments`")
public class AssessmentAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`AssessmentId`", nullable = false)
    private Integer assessmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`AssessmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Assessment assessment;

    @Column(name = "`Scope`", nullable = false)
    private int scope = 1;

    @Column(name = "`CourseVersionId`")
    private Integer courseVersionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseVersionId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private CourseVersion courseVersion;

    @Column(name = "`CourseArticleId`")
    private Integer courseArticleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseArticleId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Article courseArticle;

    @Column(name = "`MentoringAssignmentId`")
    private Integer mentoringAssignmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`MentoringAssignmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringAssignment mentoringAssignment;

    @Column(name = "`AvailableFromUtc`", nullable = false)
    private Instant availableFromUtc;

    @Column(name = "`AvailableUntilUtc`", nullable = false)
    private Instant availableUntilUtc;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;
}
