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
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`EmployeeArticleProgress`")
public class EmployeeArticleProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`ArticleAssignmentId`", nullable = false)
    private Integer articleAssignmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`ArticleAssignmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private ArticleAssignment articleAssignment;

    @Column(name = "`MentoringAssignmentEnrollmentId`", nullable = false)
    private Integer mentoringAssignmentEnrollmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`MentoringAssignmentEnrollmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringAssignmentEnrollment mentoringAssignmentEnrollment;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;

    @Column(name = "`ProgressPercent`", nullable = false)
    private int progressPercent;

    @Column(name = "`FirstOpenedAtUtc`")
    private Instant firstOpenedAtUtc;

    @Column(name = "`LastVisitedAtUtc`")
    private Instant lastVisitedAtUtc;

    @Column(name = "`CompletedAtUtc`")
    private Instant completedAtUtc;

    @Column(name = "`CompletionSource`")
    private Integer completionSource;

    @Column(name = "`CompletedByPersonId`")
    private Integer completedByPersonId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CompletedByPersonId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Person completedByPerson;

    @Column(name = "`LastPositionSeconds`")
    private Long lastPositionSeconds;

    @Column(name = "`TimeSpentSeconds`")
    private Long timeSpentSeconds;

    @Column(name = "`CreatedAtUtc`", nullable = false)
    private Instant createdAtUtc = Instant.now();

    @Column(name = "`UpdatedAtUtc`", nullable = false)
    private Instant updatedAtUtc = Instant.now();
}
