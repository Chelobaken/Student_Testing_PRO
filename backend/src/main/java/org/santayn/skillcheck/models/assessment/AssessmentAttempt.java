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
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`AssessmentAttempts`")
public class AssessmentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`Ordinal`", nullable = false)
    private int ordinal = 1;

    @Column(name = "`AssessmentAssignmentId`", nullable = false)
    private Integer assessmentAssignmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`AssessmentAssignmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private AssessmentAssignment assessmentAssignment;

    @Column(name = "`PersonId`", nullable = false)
    private Integer personId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`PersonId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Person person;

    @Column(name = "`MentoringAssignmentEnrollmentId`")
    private Integer mentoringAssignmentEnrollmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`MentoringAssignmentEnrollmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringAssignmentEnrollment mentoringAssignmentEnrollment;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;

    @Column(name = "`StartedAt`", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "`CompletedAt`")
    private Instant completedAt;

    @Column(name = "`Score`", precision = 8, scale = 2)
    private BigDecimal score;
}
