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
import org.santayn.skillcheck.models.mentor.MentoringAssignment;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`ArticleAssignments`")
public class ArticleAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`MentoringAssignmentId`", nullable = false)
    private Integer mentoringAssignmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`MentoringAssignmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringAssignment mentoringAssignment;

    @Column(name = "`CourseArticleId`", nullable = false)
    private Integer courseArticleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseArticleId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Article courseArticle;

    @Column(name = "`AvailableFromUtc`")
    private Instant availableFromUtc;

    @Column(name = "`DueToUtc`")
    private Instant dueToUtc;

    @Column(name = "`ClosedAtUtc`")
    private Instant closedAtUtc;

    @Column(name = "`IsRequired`", nullable = false)
    private boolean required = true;

    @Column(name = "`MinProgressPercent`", nullable = false)
    private int minProgressPercent = 100;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;

    @Column(name = "`CreatedAtUtc`", nullable = false)
    private Instant createdAtUtc = Instant.now();

    @Column(name = "`SnapshotCourseVersionId`")
    private Integer snapshotCourseVersionId;

    @Column(name = "`SnapshotTeamId`", nullable = false)
    private Integer snapshotTeamId;

    @Column(name = "`SnapshotMentorPersonId`", nullable = false)
    private Integer snapshotMentorPersonId;

    @Column(name = "`SnapshotPeriod`", nullable = false)
    private int snapshotPeriod;

    @Column(name = "`SnapshotPlanYear`", nullable = false)
    private int snapshotPlanYear;
}
