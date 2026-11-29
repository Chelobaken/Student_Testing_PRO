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
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.topic.Topic;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`AssessmentQuestionSelectionRules`")
public class AssessmentQuestionSelectionRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Long id;

    @Column(name = "`AssessmentId`", nullable = false)
    private Integer assessmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`AssessmentId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Assessment assessment;

    @Column(name = "`CourseArticleId`")
    private Integer courseArticleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseArticleId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Article courseArticle;

    @Column(name = "`TopicId`")
    private Integer topicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`TopicId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Topic topic;

    @Column(name = "`QuestionCount`", nullable = false)
    private int questionCount = 1;

    @Column(name = "`TextQuestionCount`", nullable = false)
    private int textQuestionCount;

    @Column(name = "`SingleAnswerQuestionCount`", nullable = false)
    private int singleAnswerQuestionCount;

    @Column(name = "`MultipleAnswerQuestionCount`", nullable = false)
    private int multipleAnswerQuestionCount;

    @Column(name = "`MatchingQuestionCount`", nullable = false)
    private int matchingQuestionCount;

    @Column(name = "`Ordinal`", nullable = false)
    private int ordinal = 1;
}
