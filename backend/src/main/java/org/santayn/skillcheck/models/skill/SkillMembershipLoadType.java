package org.santayn.skillcheck.models.skill;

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
import org.santayn.skillcheck.models.mentor.MentoringLoadType;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`SkillMembershipLoadTypes`")
public class SkillMembershipLoadType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`SkillMembershipId`", nullable = false)
    private Integer skillMembershipId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillMembershipId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private SkillMembership skillMembership;

    @Column(name = "`MentoringLoadTypeId`", nullable = false)
    private Integer mentoringLoadTypeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`MentoringLoadTypeId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringLoadType mentoringLoadType;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;

    @Column(name = "`AssignedAtUtc`", nullable = false)
    private Instant assignedAtUtc = Instant.now();

    @Column(name = "`RemovedAtUtc`")
    private Instant removedAtUtc;

    @Column(name = "`Notes`", length = 1000)
    private String notes;
}
