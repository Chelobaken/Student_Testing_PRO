package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.QuestionOptionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.SkillMembershipLoadTypeRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentQuestionSelectionRuleRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CurrentUserAccessService {

    private final UserRegisterService userRegisterService;
    private final SkillMembershipRepository skillMembershipRepository;
    private final TopicRepository topicRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final ArticleRepository articleRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final CourseTemplateRepository courseTemplateRepository;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentQuestionSelectionRuleRepository selectionRuleRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final MentoringAssignmentRepository mentoringAssignmentRepository;
    private final MentoringAssignmentEnrollmentRepository enrollmentRepository;
    private final ArticleAssignmentRepository articleAssignmentRepository;
    private final SkillMembershipLoadTypeRepository skillMembershipLoadTypeRepository;

    public UserRegisterService.CurrentUser currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new BadCredentialsException("Authentication is required.");
        }
        return userRegisterService.currentUser(authentication.getName());
    }

    public boolean isAdmin(Authentication authentication) {
        return hasRole(currentUser(authentication), "ADMIN");
    }

    public boolean isMentorOrAdmin(Authentication authentication) {
        UserRegisterService.CurrentUser user = currentUser(authentication);
        return hasRole(user, "ADMIN") || hasRole(user, "MENTOR");
    }

    public boolean isMentor(Authentication authentication) {
        return hasRole(currentUser(authentication), "MENTOR");
    }

    public Integer currentPersonId(Authentication authentication) {
        Integer personId = currentUser(authentication).personId();
        if (personId == null) {
            throw new AccessDeniedException("Current user is not bound to a person.");
        }
        return personId;
    }

    public void requireSkillMembershipOwner(Authentication authentication, Integer skillMembershipId) {
        if (isAdmin(authentication)) {
            return;
        }
        if (skillMembershipId == null) {
            throw new AccessDeniedException("Skill membership is required.");
        }
        SkillMembership membership = skillMembershipRepository.findById(skillMembershipId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Skill membership not found: " + skillMembershipId
                ));
        if (membership.getRole() != 1
                || !Objects.equals(membership.getPersonId(), currentPersonId(authentication))) {
            throw new AccessDeniedException("Skill membership belongs to another user.");
        }
    }

    public void requireSkillMembershipRead(Authentication authentication, Integer skillMembershipId) {
        var membership = skillMembershipRepository.findById(skillMembershipId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Skill membership not found: " + skillMembershipId
                ));
        if (isAdmin(authentication)) {
            return;
        }
        Integer personId = currentPersonId(authentication);
        if (Objects.equals(membership.getPersonId(), personId)) {
            return;
        }
        var currentTeamIds = teamMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(personId)
                .stream()
                .map(teamMembership -> teamMembership.getTeamId())
                .collect(java.util.stream.Collectors.toSet());
        boolean visibleThroughAssignment = mentoringAssignmentRepository
                .findBySkillMembershipId(skillMembershipId)
                .stream()
                .anyMatch(assignment -> currentTeamIds.contains(assignment.getTeamId()));
        if (!visibleThroughAssignment) {
            throw new AccessDeniedException("Skill membership is not visible to current user.");
        }
    }

    public void requireTopicOwner(Authentication authentication, Integer topicId) {
        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found: " + topicId));
        requireSkillMembershipOwner(authentication, topic.getSkillMembershipId());
    }

    public void requireSkillOwner(Authentication authentication, Integer skillId) {
        if (isAdmin(authentication)) {
            return;
        }
        if (!skillMembershipRepository.existsBySkillIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(
                skillId, currentPersonId(authentication), 1
        )) {
            throw new AccessDeniedException("Skill does not belong to current mentor.");
        }
    }

    public void requireAssessmentOwner(Authentication authentication, Integer assessmentId) {
        var assessment = assessmentRepository.findById(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found: " + assessmentId));
        if (isAdmin(authentication)) {
            return;
        }
        Integer personId = currentPersonId(authentication);
        if (assessment.getAuthorPersonId() != null) {
            if (!Objects.equals(assessment.getAuthorPersonId(), personId)) {
                throw new AccessDeniedException("Assessment belongs to another user.");
            }
            return;
        }
        var rules = selectionRuleRepository.findByAssessmentIdOrderByOrdinalAsc(assessmentId);
        if (rules.isEmpty()) {
            throw new AccessDeniedException("Legacy assessment without an owner is admin-only.");
        }
        for (var rule : rules) {
            boolean hasOwnedTarget = false;
            if (rule.getTopicId() != null) {
                requireTopicOwner(authentication, rule.getTopicId());
                hasOwnedTarget = true;
            }
            if (rule.getCourseArticleId() != null) {
                requireArticleOwner(authentication, rule.getCourseArticleId());
                hasOwnedTarget = true;
            }
            if (!hasOwnedTarget) {
                throw new AccessDeniedException("Legacy assessment has an ownerless selection rule.");
            }
        }
    }

    public boolean canManageAssessment(Authentication authentication, Integer assessmentId) {
        try {
            requireAssessmentOwner(authentication, assessmentId);
            return true;
        } catch (AccessDeniedException ignored) {
            return false;
        }
    }

    public void requireCourseTemplateOwner(Authentication authentication, Integer templateId) {
        var template = courseTemplateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Course template not found: " + templateId));
        if (!isAdmin(authentication)
                && !Objects.equals(template.getAuthorPersonId(), currentPersonId(authentication))) {
            throw new AccessDeniedException("Course template belongs to another user.");
        }
    }

    public void requireCourseVersionOwner(Authentication authentication, Integer versionId) {
        Integer templateId = courseVersionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Course version not found: " + versionId))
                .getCourseTemplateId();
        requireCourseTemplateOwner(authentication, templateId);
    }

    public void requireTeamMember(Authentication authentication, Integer teamId) {
        if (isAdmin(authentication)) {
            return;
        }
        if (!teamMembershipRepository.existsByTeamIdAndPersonIdAndRoleAndRemovedAtUtcIsNull(
                teamId, currentPersonId(authentication), 1
        )) {
            throw new AccessDeniedException("Current employee is not a member of this team.");
        }
    }

    public void requireTeamMembershipOwner(Authentication authentication, Integer teamMembershipId) {
        var membership = teamMembershipRepository.findById(teamMembershipId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team membership not found: " + teamMembershipId
                ));
        if (isAdmin(authentication)) {
            return;
        }
        Integer personId = currentPersonId(authentication);
        if (Objects.equals(membership.getPersonId(), personId)) {
            return;
        }
        if (isMentor(authentication)) {
            var ownedSkillMembershipIds = skillMembershipRepository
                    .findByPersonIdAndRemovedAtUtcIsNull(personId)
                    .stream()
                    .filter(skillMembership -> skillMembership.getRole() == 1)
                    .map(SkillMembership::getId)
                    .collect(java.util.stream.Collectors.toSet());
            boolean teachesTeam = mentoringAssignmentRepository.findByTeamId(membership.getTeamId())
                    .stream()
                    .anyMatch(assignment -> ownedSkillMembershipIds.contains(assignment.getSkillMembershipId()));
            if (teachesTeam) {
                return;
            }
        }
        throw new AccessDeniedException("Team membership belongs to another person.");
    }

    public void requireMentoringAssignmentOwner(Authentication authentication, Integer assignmentId) {
        var assignment = mentoringAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentoring assignment not found: " + assignmentId));
        requireSkillMembershipOwner(authentication, assignment.getSkillMembershipId());
    }

    public void requireMentoringAssignmentAccess(Authentication authentication, Integer assignmentId) {
        if (isMentorOrAdmin(authentication)) {
            requireMentoringAssignmentOwner(authentication, assignmentId);
            return;
        }
        var assignment = mentoringAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentoring assignment not found: " + assignmentId));
        requireTeamMember(authentication, assignment.getTeamId());
    }

    public void requireEnrollmentAccess(Authentication authentication, Integer enrollmentId) {
        var enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Mentoring assignment enrollment not found: " + enrollmentId
                ));
        if (isMentorOrAdmin(authentication)) {
            requireMentoringAssignmentOwner(authentication, enrollment.getMentoringAssignmentId());
        } else {
            requireTeamMembershipOwner(authentication, enrollment.getTeamMembershipId());
        }
    }

    public void requireArticleAssignmentOwner(Authentication authentication, Integer articleAssignmentId) {
        Integer mentoringAssignmentId = articleAssignmentRepository.findById(articleAssignmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Article assignment not found: " + articleAssignmentId
                ))
                .getMentoringAssignmentId();
        requireMentoringAssignmentOwner(authentication, mentoringAssignmentId);
    }

    public void requireSkillLoadTypeOwner(Authentication authentication, Integer skillLoadTypeId) {
        Integer skillMembershipId = skillMembershipLoadTypeRepository.findById(skillLoadTypeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Skill load type not found: " + skillLoadTypeId
                ))
                .getSkillMembershipId();
        requireSkillMembershipOwner(authentication, skillMembershipId);
    }

    public void requireQuestionOwner(Authentication authentication, Long questionId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found: " + questionId));
        requireQuestionContextOwner(authentication, question.getTopicId(), question.getCourseArticleId(), question.getAssessmentId());
    }

    public void requireOptionOwner(Authentication authentication, Long optionId) {
        Long questionId = questionOptionRepository.findById(optionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question option not found: " + optionId))
                .getAssessmentQuestionId();
        requireQuestionOwner(authentication, questionId);
    }

    public void requireQuestionContextOwner(Authentication authentication,
                                            Integer topicId,
                                            Integer courseArticleId,
                                            Integer assessmentId) {
        if (isAdmin(authentication)) {
            return;
        }
        boolean hasContext = false;
        if (topicId != null) {
            requireTopicOwner(authentication, topicId);
            hasContext = true;
        }
        if (courseArticleId != null) {
            requireArticleOwner(authentication, courseArticleId);
            hasContext = true;
        }
        if (assessmentId != null) {
            requireAssessmentOwner(authentication, assessmentId);
            hasContext = true;
        }
        if (!hasContext) {
            throw new AccessDeniedException(
                    "Mentor questions must belong to an owned assessment, topic or article."
            );
        }
    }

    public void requireArticleOwner(Authentication authentication, Integer articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("Course article not found: " + articleId));
        if (isAdmin(authentication)) {
            return;
        }
        if (article.getSkillMembershipId() != null) {
            requireSkillMembershipOwner(authentication, article.getSkillMembershipId());
            return;
        }
        Integer personId = currentPersonId(authentication);
        boolean owned = courseVersionRepository.findById(article.getCourseVersionId())
                .flatMap(version -> courseTemplateRepository.findById(version.getCourseTemplateId()))
                .map(template -> Objects.equals(template.getAuthorPersonId(), personId))
                .orElse(false);
        if (!owned) {
            throw new AccessDeniedException("Course article belongs to another user.");
        }
    }

    private static boolean hasRole(UserRegisterService.CurrentUser user, String expectedRole) {
        if (user.roles() == null) {
            return false;
        }
        String expected = expectedRole.toUpperCase(Locale.ROOT);
        return user.roles().stream()
                .filter(Objects::nonNull)
                .map(role -> role.trim().toUpperCase(Locale.ROOT))
                .anyMatch(role -> role.equals(expected) || role.equals("ROLE_" + expected));
    }
}
