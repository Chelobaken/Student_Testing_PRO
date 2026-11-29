package org.santayn.skillcheck.web.dto.platform;

import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.department.Department;
import org.santayn.skillcheck.models.department.DepartmentMembership;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleAssignment;
import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.santayn.skillcheck.models.article.EmployeeArticleProgress;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionOption;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.question.SelectedOption;
import org.santayn.skillcheck.models.role.Permission;
import org.santayn.skillcheck.models.role.Role;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.skill.SkillMembershipLoadType;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.santayn.skillcheck.models.mentor.MentoringLoadType;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.models.assessment.AssessmentQuestionSelectionRule;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.models.user.User;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class ApiResponses {

    private ApiResponses() {
    }

    public static <T, R> List<R> list(Collection<T> items, Function<T, R> mapper) {
        return items.stream().map(mapper).toList();
    }

    public static DepartmentResponse department(Department item) {
        return new DepartmentResponse(item.getId(), item.getName(), item.getCode(), item.getDescription());
    }

    public static TeamResponse team(Team item) {
        return new TeamResponse(item.getId(), item.getName(), item.getCode(), item.getDepartmentId());
    }

    public static SkillResponse skill(Skill item) {
        return new SkillResponse(item.getId(), item.getName(), item.getDescription());
    }

    public static PersonResponse person(Person item) {
        return new PersonResponse(
                item.getId(),
                item.getFirstName(),
                item.getLastName(),
                item.getDateOfBirth(),
                item.getEmail(),
                item.getPhone()
        );
    }

    public static UserResponse user(User item) {
        return new UserResponse(
                item.getId(),
                item.getLogin(),
                item.isActive(),
                item.getPersonId(),
                roleNames(item),
                permissionNames(item)
        );
    }

    public static RoleResponse role(Role item) {
        return new RoleResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                list(item.getPermissions(), ApiResponses::permission)
        );
    }

    public static PermissionResponse permission(Permission item) {
        return new PermissionResponse(item.getId(), item.getName(), item.getDescription());
    }

    public static DepartmentMembershipResponse departmentMembership(DepartmentMembership item) {
        return new DepartmentMembershipResponse(
                item.getId(),
                item.getDepartmentId(),
                item.getPersonId(),
                item.getRole(),
                item.getStatus(),
                item.getAssignedAtUtc(),
                item.getRemovedAtUtc(),
                item.getNotes()
        );
    }

    public static TeamMembershipResponse teamMembership(TeamMembership item) {
        return new TeamMembershipResponse(
                item.getId(),
                item.getTeamId(),
                item.getPersonId(),
                item.getRole(),
                item.getStatus(),
                item.getAssignedAtUtc(),
                item.getRemovedAtUtc(),
                item.getNotes()
        );
    }

    public static SkillMembershipResponse skillMembership(SkillMembership item) {
        return new SkillMembershipResponse(
                item.getId(),
                item.getSkillId(),
                item.getPersonId(),
                item.getRole(),
                item.getStatus(),
                item.getAssignedAtUtc(),
                item.getRemovedAtUtc(),
                item.getNotes()
        );
    }

    public static MentoringLoadTypeResponse mentoringLoadType(MentoringLoadType item) {
        return new MentoringLoadTypeResponse(item.getId(), item.getName(), item.getDescription());
    }

    public static SkillMembershipLoadTypeResponse skillMembershipLoadType(SkillMembershipLoadType item) {
        return new SkillMembershipLoadTypeResponse(
                item.getId(),
                item.getSkillMembershipId(),
                item.getMentoringLoadTypeId(),
                item.getStatus(),
                item.getAssignedAtUtc(),
                item.getRemovedAtUtc(),
                item.getNotes()
        );
    }

    public static CourseTemplateResponse courseTemplate(CourseTemplate item) {
        return new CourseTemplateResponse(
                item.getId(),
                item.getSkillId(),
                item.getAuthorPersonId(),
                item.getName(),
                item.isPublicVisible(),
                item.getCreatedAt()
        );
    }

    public static CourseVersionResponse courseVersion(CourseVersion item) {
        return new CourseVersionResponse(
                item.getId(),
                item.getCourseTemplateId(),
                item.getVersionNumber(),
                item.getTitle(),
                item.getDescription(),
                item.isPublished(),
                item.getCreatedByPersonId(),
                item.getPublishedAtUtc(),
                item.getPublishedByPersonId(),
                item.getChangeNotes(),
                item.getCreatedAt()
        );
    }

    public static ArticleResponse article(Article item) {
        return new ArticleResponse(
                item.getId(),
                item.getSkillId(),
                item.getSkillMembershipId(),
                item.getCourseVersionId(),
                item.getOrdinal(),
                item.getTitle(),
                item.getDescription(),
                item.getContentFolderKey(),
                item.getLinkedAssessmentId(),
                item.isPublicVisible(),
                item.getBody()
        );
    }

    public static ArticleMaterialResponse articleMaterial(ArticleMaterial item) {
        return new ArticleMaterialResponse(
                item.getId(),
                item.getCourseArticleId(),
                item.getFileName(),
                item.getContentType(),
                item.getSizeBytes(),
                item.getUploadedAtUtc()
        );
    }

    public static TopicResponse topic(Topic item) {
        return new TopicResponse(
                item.getId(),
                item.getSkillId(),
                item.getSkillMembershipId(),
                item.getCourseArticleId(),
                item.getOrdinal(),
                item.getName(),
                item.getDescription()
        );
    }

    public static MentoringAssignmentResponse mentoringAssignment(MentoringAssignment item) {
        return new MentoringAssignmentResponse(
                item.getId(),
                item.getSkillMembershipId(),
                item.getTeamId(),
                item.getLoadTypeId(),
                item.getCourseVersionId(),
                item.getPeriod(),
                item.getLevel(),
                item.getPlanYear(),
                item.getHoursPerWeek(),
                item.getStatus(),
                item.getNotes()
        );
    }

    public static MentoringAssignmentEnrollmentResponse mentoringAssignmentEnrollment(MentoringAssignmentEnrollment item) {
        return new MentoringAssignmentEnrollmentResponse(
                item.getId(),
                item.getMentoringAssignmentId(),
                item.getTeamMembershipId(),
                item.getTeamId(),
                item.getStatus(),
                item.getEnrolledAtUtc(),
                item.getRemovedAtUtc()
        );
    }

    public static ArticleAssignmentResponse articleAssignment(ArticleAssignment item) {
        return new ArticleAssignmentResponse(
                item.getId(),
                item.getMentoringAssignmentId(),
                item.getCourseArticleId(),
                item.getAvailableFromUtc(),
                item.getDueToUtc(),
                item.getClosedAtUtc(),
                item.isRequired(),
                item.getMinProgressPercent(),
                item.getStatus(),
                item.getCreatedAtUtc(),
                item.getSnapshotCourseVersionId(),
                item.getSnapshotTeamId(),
                item.getSnapshotMentorPersonId(),
                item.getSnapshotPeriod(),
                item.getSnapshotPlanYear()
        );
    }

    public static EmployeeArticleProgressResponse employeeArticleProgress(EmployeeArticleProgress item) {
        return new EmployeeArticleProgressResponse(
                item.getId(),
                item.getArticleAssignmentId(),
                item.getMentoringAssignmentEnrollmentId(),
                item.getStatus(),
                item.getProgressPercent(),
                item.getFirstOpenedAtUtc(),
                item.getLastVisitedAtUtc(),
                item.getCompletedAtUtc(),
                item.getCompletionSource(),
                item.getCompletedByPersonId(),
                item.getLastPositionSeconds(),
                item.getTimeSpentSeconds(),
                item.getCreatedAtUtc(),
                item.getUpdatedAtUtc()
        );
    }

    public static AssessmentResponse assessment(Assessment item) {
        return new AssessmentResponse(
                item.getId(),
                item.getTitle(),
                item.getDescription(),
                item.getDuration(),
                item.getAttemptsAllowed(),
                item.getQuestionCount(),
                item.isShowAiFeedback()
        );
    }

    public static QuestionResponseDto question(Question item) {
        return new QuestionResponseDto(
                item.getId(),
                item.getAssessmentId(),
                item.getCourseArticleId(),
                item.getTopicId(),
                item.getType(),
                item.getQuestion(),
                item.getPoints(),
                item.getOrdinal(),
                item.getCorrectAnswer(),
                matchingPairs(item),
                item.isActive(),
                item.getGradingCriteria()
        );
    }

    public static QuestionOptionResponse questionOption(QuestionOption item) {
        return new QuestionOptionResponse(
                item.getId(),
                item.getAssessmentQuestionId(),
                item.getText(),
                item.getOrdinal(),
                item.isCorrect()
        );
    }

    public static AssessmentQuestionSelectionRuleResponse assessmentQuestionSelectionRule(AssessmentQuestionSelectionRule item) {
        return new AssessmentQuestionSelectionRuleResponse(
                item.getId(),
                item.getAssessmentId(),
                item.getCourseArticleId(),
                item.getTopicId(),
                item.getQuestionCount(),
                item.getTextQuestionCount(),
                item.getSingleAnswerQuestionCount(),
                item.getMultipleAnswerQuestionCount(),
                item.getMatchingQuestionCount(),
                item.getOrdinal()
        );
    }

    public static AssessmentAssignmentResponse assessmentAssignment(AssessmentAssignment item) {
        return new AssessmentAssignmentResponse(
                item.getId(),
                item.getAssessmentId(),
                item.getScope(),
                item.getCourseVersionId(),
                item.getCourseArticleId(),
                item.getMentoringAssignmentId(),
                item.getAvailableFromUtc(),
                item.getAvailableUntilUtc(),
                item.getStatus()
        );
    }

    public static AssessmentAttemptResponse assessmentAttempt(AssessmentAttempt item) {
        return new AssessmentAttemptResponse(
                item.getId(),
                item.getOrdinal(),
                item.getAssessmentAssignmentId(),
                item.getPersonId(),
                item.getMentoringAssignmentEnrollmentId(),
                item.getStatus(),
                item.getStartedAt(),
                item.getCompletedAt(),
                item.getScore()
        );
    }

    public static QuestionAnswerResponse questionResponse(QuestionResponse item) {
        return new QuestionAnswerResponse(
                item.getId(),
                item.getAssessmentAttemptId(),
                item.getAssessmentQuestionId(),
                item.getAnswerText(),
                item.getCorrect(),
                item.getAwardedPoints()
        );
    }

    public static SelectedOptionResponse selectedOption(SelectedOption item) {
        return new SelectedOptionResponse(item.getId(), item.getQuestionResponseId(), item.getQuestionOptionId());
    }

    private static List<MatchingPairResponse> matchingPairs(Question question) {
        return QuestionTypeSupport.parseMatchingPairs(question.getCorrectAnswer())
                .stream()
                .map(pair -> new MatchingPairResponse(pair.ordinal(), pair.left(), pair.right()))
                .toList();
    }

    private static Set<String> roleNames(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .filter(name -> name != null && !name.isBlank())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> permissionNames(User user) {
        Set<String> names = user.getPermissions().stream()
                .map(Permission::getName)
                .filter(name -> name != null && !name.isBlank())
                .collect(Collectors.toCollection(TreeSet::new));

        for (Role role : user.getRoles()) {
            for (Permission permission : role.getPermissions()) {
                if (permission.getName() != null && !permission.getName().isBlank()) {
                    names.add(permission.getName());
                }
            }
        }

        return names;
    }

    public record DepartmentResponse(Integer id, String name, String code, String description) {
    }

    public record TeamResponse(Integer id, String name, String code, Integer departmentId) {
    }

    public record SkillResponse(Integer id, String name, String description) {
    }

    public record PersonResponse(Integer id, String firstName, String lastName, LocalDate dateOfBirth, String email, String phone) {
    }

    public record UserResponse(Integer id, String login, boolean active, Integer personId, Set<String> roles, Set<String> permissions) {
    }

    public record RoleResponse(Integer id, String name, String description, List<PermissionResponse> permissions) {
    }

    public record PermissionResponse(Integer id, String name, String description) {
    }

    public record DepartmentMembershipResponse(Integer id, Integer departmentId, Integer personId, int role, int status,
                                            Instant assignedAtUtc, Instant removedAtUtc, String notes) {
    }

    public record TeamMembershipResponse(Integer id, Integer teamId, Integer personId, int role, int status,
                                          Instant assignedAtUtc, Instant removedAtUtc, String notes) {
    }

    public record SkillMembershipResponse(Integer id, Integer skillId, Integer personId, int role, int status,
                                            Instant assignedAtUtc, Instant removedAtUtc, String notes) {
    }

    public record MentoringLoadTypeResponse(Integer id, String name, String description) {
    }

    public record SkillMembershipLoadTypeResponse(Integer id, Integer skillMembershipId, Integer mentoringLoadTypeId,
                                                    int status, Instant assignedAtUtc, Instant removedAtUtc, String notes) {
    }

    public record CourseTemplateResponse(Integer id, Integer skillId, Integer authorPersonId, String name,
                                         boolean publicVisible, Instant createdAt) {
    }

    public record CourseVersionResponse(Integer id, Integer courseTemplateId, int versionNumber, String title,
                                        String description, boolean published, Integer createdByPersonId,
                                        Instant publishedAtUtc, Integer publishedByPersonId, String changeNotes,
                                        Instant createdAt) {
    }

    public record ArticleResponse(Integer id, Integer skillId, Integer skillMembershipId, Integer courseVersionId,
                                  int ordinal, String title, String description, String contentFolderKey,
                                  Integer linkedAssessmentId, boolean publicVisible, String body) {
    }

    public record ArticleMaterialResponse(Integer id,
                                          Integer courseArticleId,
                                          String fileName,
                                          String contentType,
                                          long sizeBytes,
                                          Instant uploadedAtUtc) {
    }

    public record TopicResponse(Integer id, Integer skillId, Integer skillMembershipId, Integer courseArticleId,
                                int ordinal, String name, String description) {
    }

    public record MentoringAssignmentResponse(Integer id, Integer skillMembershipId, Integer teamId, Integer loadTypeId,
                                             Integer courseVersionId, int period, Integer level, int planYear,
                                             BigDecimal hoursPerWeek, int status, String notes) {
    }

    public record MentoringAssignmentEnrollmentResponse(Integer id, Integer mentoringAssignmentId, Integer teamMembershipId,
                                                       Integer teamId, int status, Instant enrolledAtUtc,
                                                       Instant removedAtUtc) {
    }

    public record ArticleAssignmentResponse(Integer id, Integer mentoringAssignmentId, Integer courseArticleId,
                                            Instant availableFromUtc, Instant dueToUtc, Instant closedAtUtc,
                                            boolean required, int minProgressPercent, int status, Instant createdAtUtc,
                                            Integer snapshotCourseVersionId, Integer snapshotTeamId,
                                            Integer snapshotMentorPersonId, int snapshotPeriod,
                                            int snapshotPlanYear) {
    }

    public record EmployeeArticleProgressResponse(Integer id, Integer articleAssignmentId,
                                                 Integer mentoringAssignmentEnrollmentId, int status,
                                                 int progressPercent, Instant firstOpenedAtUtc,
                                                 Instant lastVisitedAtUtc, Instant completedAtUtc,
                                                 Integer completionSource, Integer completedByPersonId,
                                                 Long lastPositionSeconds, Long timeSpentSeconds,
                                                 Instant createdAtUtc, Instant updatedAtUtc) {
    }

    public record AssessmentResponse(Integer id, String title, String description, LocalTime duration,
                               int attemptsAllowed, int questionCount, boolean showAiFeedback) {
    }

    public record QuestionResponseDto(Long id, Integer assessmentId, Integer courseArticleId, Integer topicId, int type,
                                      String question, BigDecimal points, int ordinal, String correctAnswer,
                                      List<MatchingPairResponse> matchingPairs,
                                      boolean active, String gradingCriteria) {
    }

    public record QuestionOptionResponse(Long id, Long assessmentQuestionId, String text, int ordinal, boolean correct) {
    }

    public record MatchingPairResponse(int ordinal, String left, String right) {
    }

    public record AssessmentQuestionSelectionRuleResponse(Long id, Integer assessmentId, Integer courseArticleId, Integer topicId,
                                                    int questionCount, int textQuestionCount,
                                                    int singleAnswerQuestionCount, int multipleAnswerQuestionCount,
                                                    int matchingQuestionCount,
                                                    int ordinal) {
    }

    public record AssessmentAssignmentResponse(Integer id, Integer assessmentId, int scope, Integer courseVersionId,
                                         Integer courseArticleId, Integer mentoringAssignmentId, Instant availableFromUtc,
                                         Instant availableUntilUtc, int status) {
    }

    public record AssessmentAttemptResponse(Integer id, int ordinal, Integer assessmentAssignmentId, Integer personId,
                                      Integer mentoringAssignmentEnrollmentId, int status, Instant startedAt,
                                      Instant completedAt, BigDecimal score) {
    }

    public record QuestionAnswerResponse(Long id, Integer assessmentAttemptId, Long assessmentQuestionId, String answerText,
                                         Boolean correct, BigDecimal awardedPoints) {
    }

    public record SelectedOptionResponse(Long id, Long questionResponseId, Long questionOptionId) {
    }
}
