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
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`QuestionResponses`")
public class QuestionResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Long id;

    @Column(name = "`AssessmentAttemptId`", nullable = false)
    private Integer assessmentAttemptId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`AssessmentAttemptId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private AssessmentAttempt assessmentAttempt;

    @Column(name = "`AssessmentQuestionId`", nullable = false)
    private Long assessmentQuestionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`AssessmentQuestionId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Question assessmentQuestion;

    @Column(name = "`AnswerText`", length = 4000)
    private String answerText;

    @Column(name = "`IsCorrect`")
    private Boolean correct;

    @Column(name = "`AwardedPoints`", precision = 8, scale = 2)
    private BigDecimal awardedPoints;

    /** Состояние проверки: {@link ResponseReview}. null у старых ответов — то же, что NONE. */
    @Column(name = "`ReviewStatus`")
    private Integer reviewStatus;

    /** Кто поставил баллы: {@link ResponseReview#GRADED_BY_AUTO} и т. д. */
    @Column(name = "`GradedBy`")
    private Integer gradedBy;

    /** Доля баллов по мнению ИИ, 0..1. */
    @Column(name = "`AiScore`", precision = 5, scale = 4)
    private BigDecimal aiScore;

    /** Уверенность ИИ в оценке, 0..1. */
    @Column(name = "`AiConfidence`", precision = 5, scale = 4)
    private BigDecimal aiConfidence;

    /** Комментарий ИИ для сотрудника: чего не хватило в ответе. */
    @Column(name = "`AiFeedback`", length = 2000)
    private String aiFeedback;

    /** Засчитанные и пропущенные критерии: {"matched": [...], "missing": [...], "suspicious": bool}. */
    @Column(name = "`AiDetailsJson`", columnDefinition = "text")
    private String aiDetailsJson;

    @Column(name = "`MentorComment`", length = 2000)
    private String mentorComment;

    @Column(name = "`GradedByPersonId`")
    private Integer gradedByPersonId;

    @Column(name = "`GradedAtUtc`")
    private Instant gradedAtUtc;

    public int reviewStatusOrNone() {
        return reviewStatus == null ? ResponseReview.NONE : reviewStatus;
    }
}
