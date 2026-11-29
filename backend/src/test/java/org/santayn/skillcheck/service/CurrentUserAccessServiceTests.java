package org.santayn.skillcheck.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.SkillMembershipLoadTypeRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentQuestionSelectionRuleRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrentUserAccessServiceTests {

    @Mock private UserRegisterService userRegisterService;
    @Mock private SkillMembershipRepository skillMembershipRepository;
    @Mock private TopicRepository topicRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private QuestionOptionRepository questionOptionRepository;
    @Mock private ArticleRepository articleRepository;
    @Mock private CourseVersionRepository courseVersionRepository;
    @Mock private CourseTemplateRepository courseTemplateRepository;
    @Mock private AssessmentRepository assessmentRepository;
    @Mock private AssessmentQuestionSelectionRuleRepository selectionRuleRepository;
    @Mock private TeamMembershipRepository teamMembershipRepository;
    @Mock private MentoringAssignmentRepository mentoringAssignmentRepository;
    @Mock private MentoringAssignmentEnrollmentRepository enrollmentRepository;
    @Mock private ArticleAssignmentRepository articleAssignmentRepository;
    @Mock private SkillMembershipLoadTypeRepository skillMembershipLoadTypeRepository;
    @Mock private Authentication authentication;

    @InjectMocks
    private CurrentUserAccessService accessService;

    @BeforeEach
    void currentMentor() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn("mentor");
        when(userRegisterService.currentUser("mentor")).thenReturn(new UserRegisterService.CurrentUser(
                1,
                "mentor",
                true,
                10,
                "Current Mentor",
                null,
                Set.of("MENTOR"),
                Set.of()
        ));
    }

    @Test
    void mentorCannotReadOrChangeForeignAssessment() {
        org.santayn.skillcheck.models.assessment.Assessment foreignAssessment = new org.santayn.skillcheck.models.assessment.Assessment();
        foreignAssessment.setId(7);
        foreignAssessment.setAuthorPersonId(99);
        when(assessmentRepository.findById(7)).thenReturn(Optional.of(foreignAssessment));

        assertThatThrownBy(() -> accessService.requireAssessmentOwner(authentication, 7))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void mentorCannotReadForeignTeamEmployee() {
        TeamMembership foreignEmployee = new TeamMembership();
        foreignEmployee.setId(22);
        foreignEmployee.setTeamId(33);
        foreignEmployee.setPersonId(99);
        foreignEmployee.setRole(1);
        when(teamMembershipRepository.findById(22)).thenReturn(Optional.of(foreignEmployee));
        when(skillMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(10)).thenReturn(List.of());
        when(mentoringAssignmentRepository.findByTeamId(33)).thenReturn(List.of());

        assertThatThrownBy(() -> accessService.requireTeamMembershipOwner(authentication, 22))
                .isInstanceOf(AccessDeniedException.class);
    }
}
