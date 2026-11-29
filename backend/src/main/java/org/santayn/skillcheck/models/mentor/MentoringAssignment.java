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
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.skill.SkillMembership;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`MentoringAssignments`")
public class MentoringAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`SkillMembershipId`", nullable = false)
    private Integer skillMembershipId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillMembershipId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private SkillMembership skillMembership;

    @Column(name = "`TeamId`", nullable = false)
    private Integer teamId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`TeamId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Team team;

    @Column(name = "`LoadTypeId`", nullable = false)
    private Integer loadTypeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`LoadTypeId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private MentoringLoadType loadType;

    @Column(name = "`CourseVersionId`")
    private Integer courseVersionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseVersionId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private CourseVersion courseVersion;

    @Column(name = "`Period`", nullable = false)
    private int period;

    @Column(name = "`Level`")
    private Integer level;

    @Column(name = "`PlanYear`", nullable = false)
    private int planYear;

    @Column(name = "`HoursPerWeek`", nullable = false, precision = 6, scale = 2)
    private BigDecimal hoursPerWeek = BigDecimal.ZERO;

    @Column(name = "`Status`", nullable = false)
    private int status = 1;

    @Column(name = "`Notes`", length = 1000)
    private String notes;
}
