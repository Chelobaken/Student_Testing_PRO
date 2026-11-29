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
import org.santayn.skillcheck.models.department.Department;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`DepartmentSkills`")
public class DepartmentSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`DepartmentId`", nullable = false)
    private Integer departmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`DepartmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Department department;

    @Column(name = "`SkillId`", nullable = false)
    private Integer skillId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`SkillId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Skill skill;
}
