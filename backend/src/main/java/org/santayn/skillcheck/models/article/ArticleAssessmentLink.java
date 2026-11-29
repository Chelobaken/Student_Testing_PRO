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
import org.santayn.skillcheck.models.assessment.Assessment;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`ArticleAssessmentLinks`")
public class ArticleAssessmentLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`CourseArticleId`", nullable = false)
    private Integer courseArticleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseArticleId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Article article;

    @Column(name = "`AssessmentId`", nullable = false)
    private Integer assessmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`AssessmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Assessment assessment;
}
