package org.santayn.skillcheck.models.question;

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
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.topic.Topic;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`AssessmentQuestions`")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Long id;

    @Column(name = "`AssessmentId`")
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

    @Column(name = "`Type`", nullable = false)
    private int type = QuestionTypeSupport.TYPE_SINGLE;

    @Column(name = "`Question`", nullable = false, length = 2000)
    private String question;

    @Column(name = "`Points`", nullable = false, precision = 8, scale = 2)
    private BigDecimal points = BigDecimal.ONE;

    @Column(name = "`Ordinal`", nullable = false)
    private int ordinal = 1;

    @Column(name = "`CorrectAnswer`", length = 4000)
    private String correctAnswer;

    @Column(name = "`IsActive`", nullable = false)
    private boolean active = true;

    /** Критерии оценивания свободного ответа: ключевые пункты и баллы за них (для ИИ и наставника). */
    @Column(name = "`GradingCriteria`", length = 4000)
    private String gradingCriteria;
}
