package org.santayn.skillcheck.models.mentor;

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
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.team.TeamMembership;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`MentoringAssignmentEnrollments`")
public class MentoringAssignmentEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`MentoringAssignmentId`", nullable = false)
    private Integer mentoringAssignmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`MentoringAssignmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringAssignment mentoringAssignment;

    @Column(name = "`TeamMembershipId`", nullable = false)
    private Integer teamMembershipId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`TeamMembershipId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private TeamMembership teamMembership;

    @Column(name = "`TeamId`", nullable = false)
    private Integer teamId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`TeamId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Team team;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;

    @Column(name = "`EnrolledAtUtc`", nullable = false)
    private Instant enrolledAtUtc = Instant.now();

    @Column(name = "`RemovedAtUtc`")
    private Instant removedAtUtc;

}
