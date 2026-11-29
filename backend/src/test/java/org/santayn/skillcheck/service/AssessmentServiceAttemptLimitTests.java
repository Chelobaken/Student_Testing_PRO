package org.santayn.skillcheck.service;

import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.SelectedOptionRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentQuestionSelectionRuleRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentServiceAttemptLimitTests {

    @Mock private AssessmentRepository assessmentRepository;
    @Mock private AssessmentAssignmentRepository assessmentAssignmentRepository;
    @Mock private AssessmentAttemptRepository assessmentAttemptRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuestionOptionRepository questionOptionRepository;
    @Mock private QuestionResponseRepository questionResponseRepository;
    @Mock private SelectedOptionRepository selectedOptionRepository;
    @Mock private PersonRepository personRepository;
    @Mock private TeamMembershipRepository teamMembershipRepository;
    @Mock private MentoringAssignmentRepository mentoringAssignmentRepository;
    @Mock private MentoringAssignmentEnrollmentRepository mentoringAssignmentEnrollmentRepository;
    @Mock private CourseVersionRepository courseVersionRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private AssessmentQuestionSelectionRuleRepository selectionRuleRepository;
    @Mock private TopicRepository topicRepository;
    @Mock private org.santayn.skillcheck.service.ai.TextAnswerGradingService textAnswerGradingService;

    @InjectMocks
    private AssessmentService assessmentService;

    @Test
    void attemptLimitIsSharedAcrossDifferentAssignmentsOfSameAssessment() {
        org.santayn.skillcheck.models.assessment.Assessment assessment = test(5, 1);
        AssessmentAssignment targetAssignment = activeAssignment(20, assessment.getId());
        AssessmentAttempt previousAttempt = new AssessmentAttempt();
        previousAttempt.setAssessmentAssignmentId(19);
        previousAttempt.setPersonId(42);
        previousAttempt.setStatus(2);

        when(assessmentAssignmentRepository.findByIdForUpdate(20)).thenReturn(Optional.of(targetAssignment));
        when(assessmentRepository.findByIdForUpdate(5)).thenReturn(Optional.of(assessment));
        when(personRepository.existsById(42)).thenReturn(true);
        when(assessmentAttemptRepository.findByAssessmentIdAndPersonId(5, 42)).thenReturn(List.of(previousAttempt));

        assertThatThrownBy(() -> assessmentService.startAttempt(20, 42, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Attempt limit exceeded");
        verify(assessmentAttemptRepository, never()).save(any());
    }

    @Test
    void parallelStartsAreProtectedByPessimisticAssignmentAndAssessmentLocks() throws Exception {
        Lock assignmentLock = AssessmentAssignmentRepository.class
                .getMethod("findByIdForUpdate", Integer.class)
                .getAnnotation(Lock.class);
        Lock assessmentLock = AssessmentRepository.class
                .getMethod("findByIdForUpdate", Integer.class)
                .getAnnotation(Lock.class);

        assertThat(assignmentLock).isNotNull();
        assertThat(assignmentLock.value()).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
        assertThat(assessmentLock).isNotNull();
        assertThat(assessmentLock.value()).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
    }

    private static org.santayn.skillcheck.models.assessment.Assessment test(int id, int attemptsAllowed) {
        org.santayn.skillcheck.models.assessment.Assessment assessment = new org.santayn.skillcheck.models.assessment.Assessment();
        assessment.setId(id);
        assessment.setAttemptsAllowed(attemptsAllowed);
        return assessment;
    }

    private static AssessmentAssignment activeAssignment(int id, int assessmentId) {
        AssessmentAssignment assignment = new AssessmentAssignment();
        assignment.setId(id);
        assignment.setAssessmentId(assessmentId);
        assignment.setStatus(2);
        assignment.setAvailableFromUtc(Instant.now().minusSeconds(60));
        assignment.setAvailableUntilUtc(Instant.now().plusSeconds(3600));
        return assignment;
    }
}
