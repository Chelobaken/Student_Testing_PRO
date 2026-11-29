package org.santayn.skillcheck.config;

import org.junit.jupiter.api.Test;
import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.santayn.skillcheck.models.mentor.MentoringLoadType;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentQuestionSelectionRule;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.models.user.User;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.DepartmentSkillRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.MentoringLoadTypeRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.santayn.skillcheck.repository.UserRepository;
import org.santayn.skillcheck.service.ArticleAssessmentLinkService;
import org.santayn.skillcheck.service.MembershipService;
import org.santayn.skillcheck.service.MentoringService;
import org.santayn.skillcheck.service.AssessmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.data-loader.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:data_loader_relationships;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS CITEXT AS VARCHAR"
})
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DataLoaderIntegrationTests {

    @Autowired private CourseTemplateRepository courseTemplateRepository;
    @Autowired private CourseVersionRepository courseVersionRepository;
    @Autowired private DataLoader dataLoader;
    @Autowired private DepartmentSkillRepository departmentSkillRepository;
    @Autowired private TeamMembershipRepository teamMembershipRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private ArticleAssignmentRepository articleAssignmentRepository;
    @Autowired private ArticleRepository articleRepository;
    @Autowired private ArticleAssessmentLinkService articleAssessmentLinkService;
    @Autowired private MembershipService membershipService;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private MentoringAssignmentEnrollmentRepository mentoringAssignmentEnrollmentRepository;
    @Autowired private MentoringAssignmentRepository mentoringAssignmentRepository;
    @Autowired private MentoringLoadTypeRepository mentoringLoadTypeRepository;
    @Autowired private MentoringService mentoringService;
    @Autowired private AssessmentAssignmentRepository assessmentAssignmentRepository;
    @Autowired private AssessmentRepository assessmentRepository;
    @Autowired private AssessmentService assessmentService;
    @Autowired private TopicRepository topicRepository;
    @Autowired private UserRepository userRepository;

    @Test
    void seedsConsistentSkillToAssessmentChains() {
        assertSeedChain(new SeedChain(
                "Informatics",
                "PI-201",
                "mentor",
                "employee",
                "Seed Informatics Template",
                "Seed Informatics Version",
                "seed-informatics-article",
                "Seed Informatics Topic",
                "Seed Informatics Assessment",
                1,
                1,
                2026,
                "2.00"
        ));
        assertSeedChain(new SeedChain(
                "Databases",
                "PI-202",
                "mentor2",
                "employee2",
                "Seed Databases Template",
                "Seed Databases Version",
                "seed-databases-article",
                "Seed Databases Topic",
                "Seed Databases Assessment",
                1,
                2,
                2026,
                "2.50"
        ));
        assertSeedChain(new SeedChain(
                "Algorithms",
                "IS-301",
                "mentor3",
                "employee3",
                "Seed Algorithms Template",
                "Seed Algorithms Version",
                "seed-algorithms-article",
                "Seed Algorithms Topic",
                "Seed Algorithms Assessment",
                2,
                1,
                2026,
                "3.00"
        ));
    }

    @Test
    void seededAssessmentsAreVisibleOnlyThroughTheirOwnSkills() {
        assertSkillAssessments("Informatics", List.of("Seed Informatics Assessment"));
        assertSkillAssessments("Databases", List.of("Seed Databases Assessment"));
        assertSkillAssessments("Algorithms", List.of("Seed Algorithms Assessment"));
    }

    @Test
    void seededMentorsHaveOneActiveSkillEach() {
        assertActiveMentorSkills("mentor", List.of("Informatics"));
        assertActiveMentorSkills("mentor2", List.of("Databases"));
        assertActiveMentorSkills("mentor3", List.of("Algorithms"));
    }

    @Test
    void rerunRetiresObsoleteSeedMentorSkillMemberships() {
        Skill informatics = skillRepository.findByName("Informatics").orElseThrow();
        Skill databases = skillRepository.findByName("Databases").orElseThrow();
        User mentor = userRepository.findByLogin("mentor").orElseThrow();
        User mentor2 = userRepository.findByLogin("mentor2").orElseThrow();

        SkillMembership obsoleteMentorDatabases = membershipService.addSkillMember(
                databases.getId(),
                mentor.getPersonId(),
                1,
                "Seed mentor assignment for Databases."
        );
        SkillMembership obsoleteMentor2Informatics = membershipService.addSkillMember(
                informatics.getId(),
                mentor2.getPersonId(),
                1,
                "Seed secondary mentor assignment for Informatics."
        );

        dataLoader.run();

        assertThat(membershipService.getSkillMembership(obsoleteMentorDatabases.getId()).getRemovedAtUtc()).isNotNull();
        assertThat(membershipService.getSkillMembership(obsoleteMentor2Informatics.getId()).getRemovedAtUtc()).isNotNull();
        assertActiveMentorSkills("mentor", List.of("Informatics"));
        assertActiveMentorSkills("mentor2", List.of("Databases"));
        assertActiveMentorSkills("mentor3", List.of("Algorithms"));
    }

    private void assertSeedChain(SeedChain expected) {
        Skill skill = skillRepository.findByName(expected.skillName()).orElseThrow();
        Team team = teamRepository.findByCode(expected.teamCode()).orElseThrow();
        User mentor = userRepository.findByLogin(expected.mentorLogin()).orElseThrow();
        User employee = userRepository.findByLogin(expected.employeeLogin()).orElseThrow();
        MentoringLoadType loadType = mentoringLoadTypeRepository.findByName("Main workload").orElseThrow();

        assertThat(departmentSkillRepository.existsByDepartmentIdAndSkillId(team.getDepartmentId(), skill.getId()))
                .as("team department is linked to skill")
                .isTrue();

        SkillMembership skillMembership = singleItem(membershipService.skillMembers(
                skill.getId(),
                mentor.getPersonId(),
                null,
                true
        ));
        assertThat(skillMembership.getRole()).isEqualTo(1);
        assertThat(skillMembership.getStatus()).isEqualTo(1);

        assertThat(mentoringService.findSkillLoadTypes(skillMembership.getId(), loadType.getId()))
                .as("mentor skill membership load type")
                .hasSize(1)
                .allSatisfy(item -> assertThat(item.getStatus()).isEqualTo(1));

        TeamMembership teamMembership = singleItem(teamMembershipRepository.findByFilters(
                team.getId(),
                employee.getPersonId(),
                null,
                true
        ));
        assertThat(teamMembership.getRole()).isEqualTo(1);
        assertThat(teamMembership.getStatus()).isEqualTo(1);

        CourseTemplate template = singleItem(courseTemplateRepository.findByFilters(
                skill.getId(),
                skillMembership.getPersonId(),
                false
        ).stream()
                .filter(item -> expected.templateName().equals(item.getName()))
                .toList());
        assertThat(template.isPublicVisible()).isTrue();

        CourseVersion version = singleItem(courseVersionRepository.findByCourseTemplateIdOrderByVersionNumberDesc(template.getId()));
        assertThat(version.getTitle()).isEqualTo(expected.versionTitle());
        assertThat(version.getCreatedByPersonId()).isEqualTo(skillMembership.getPersonId());
        assertThat(version.isPublished()).isTrue();
        assertThat(version.getPublishedByPersonId()).isEqualTo(skillMembership.getPersonId());

        Article article = singleItem(articleRepository.findBySkillMembershipIdOrderByOrdinalAsc(skillMembership.getId())
                .stream()
                .filter(item -> expected.contentFolderKey().equals(item.getContentFolderKey()))
                .toList());
        assertThat(article.getSkillId()).isEqualTo(skill.getId());
        assertThat(article.getSkillMembershipId()).isEqualTo(skillMembership.getId());
        assertThat(article.getCourseVersionId()).isEqualTo(version.getId());
        assertThat(article.isPublicVisible()).isTrue();

        Topic topic = singleItem(topicRepository.findByCourseArticleIdOrderByOrdinalAsc(article.getId())
                .stream()
                .filter(item -> expected.topicName().equals(item.getName()))
                .toList());
        assertThat(topic.getSkillId()).isEqualTo(skill.getId());
        assertThat(topic.getSkillMembershipId()).isEqualTo(skillMembership.getId());
        assertThat(topic.getCourseArticleId()).isEqualTo(article.getId());

        org.santayn.skillcheck.models.assessment.Assessment assessment = seededAssessment(expected.assessmentTitle());
        assertThat(assessmentRepository.existsInSkill(assessment.getId(), skill.getId())).isTrue();
        assertThat(article.getLinkedAssessmentId()).isEqualTo(assessment.getId());
        assertThat(articleAssessmentLinkService.findAssessmentIdsByArticleId(article.getId())).containsExactly(assessment.getId());

        AssessmentQuestionSelectionRule rule = singleItem(assessmentService.findSelectionRules(assessment.getId()));
        assertThat(rule.getCourseArticleId()).isEqualTo(article.getId());
        assertThat(rule.getTopicId()).isEqualTo(topic.getId());
        assertThat(rule.getQuestionCount()).isEqualTo(4);
        assertThat(rule.getSingleAnswerQuestionCount()).isEqualTo(1);
        assertThat(rule.getMultipleAnswerQuestionCount()).isEqualTo(1);
        assertThat(rule.getMatchingQuestionCount()).isEqualTo(1);
        assertThat(rule.getTextQuestionCount()).isEqualTo(1);

        assertThat(questionRepository.findByTopicIdAndAssessmentIdIsNullAndActiveTrueOrderByOrdinalAsc(topic.getId()))
                .hasSize(4);
        assertThat(questionTypesByCount(topic))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        QuestionTypeSupport.TYPE_SINGLE, 1L,
                        QuestionTypeSupport.TYPE_MULTIPLE, 1L,
                        QuestionTypeSupport.TYPE_MATCHING, 1L,
                        QuestionTypeSupport.TYPE_TEXT, 1L
                ));
        assertThat(assessmentService.randomQuestionsForAssessment(assessment.getId())).hasSize(4);

        MentoringAssignment assignment = singleItem(mentoringAssignmentRepository.findByFilters(
                team.getId(),
                skillMembership.getId(),
                version.getId(),
                null,
                loadType.getId(),
                expected.level(),
                expected.period(),
                expected.planYear(),
                1
        ));
        assertThat(assignment.getHoursPerWeek()).isEqualByComparingTo(new BigDecimal(expected.hoursPerWeek()));

        MentoringAssignmentEnrollment enrollment = singleItem(mentoringAssignmentEnrollmentRepository.findByFilters(
                assignment.getId(),
                teamMembership.getId(),
                team.getId(),
                1
        ));
        assertThat(enrollment.getRemovedAtUtc()).isNull();

        assertThat(articleAssignmentRepository.findByMentoringAssignmentIdAndCourseArticleId(
                assignment.getId(),
                article.getId()
        )).isPresent();

        AssessmentAssignment articleAssessmentAssignment = assessmentAssignmentRepository
                .findFirstByAssessmentIdAndCourseArticleId(assessment.getId(), article.getId())
                .orElseThrow();
        assertThat(articleAssessmentAssignment.getScope()).isEqualTo(3);
        assertThat(articleAssessmentAssignment.getStatus()).isEqualTo(2);
    }

    private void assertSkillAssessments(String skillName, List<String> assessmentTitles) {
        Skill skill = skillRepository.findByName(skillName).orElseThrow();
        assertThat(assessmentService.findAll(skill.getId()))
                .extracting(org.santayn.skillcheck.models.assessment.Assessment::getTitle)
                .containsExactlyElementsOf(assessmentTitles);
    }

    private void assertActiveMentorSkills(String mentorLogin, List<String> skillNames) {
        User mentor = userRepository.findByLogin(mentorLogin).orElseThrow();
        assertThat(membershipService.skillMembers(null, mentor.getPersonId(), null, true))
                .filteredOn(membership -> membership.getRole() == 1)
                .extracting(membership -> skillRepository.findById(membership.getSkillId()).orElseThrow().getName())
                .containsExactlyInAnyOrderElementsOf(skillNames);
    }

    private org.santayn.skillcheck.models.assessment.Assessment seededAssessment(String title) {
        return singleItem(assessmentRepository.findAll()
                .stream()
                .filter(item -> title.equals(item.getTitle()))
                .toList());
    }

    private Map<Integer, Long> questionTypesByCount(Topic topic) {
        return questionRepository.findByTopicIdAndAssessmentIdIsNullAndActiveTrueOrderByOrdinalAsc(topic.getId())
                .stream()
                .collect(Collectors.groupingBy(
                        Question::getType,
                        Collectors.counting()
                ));
    }

    private static <T> T singleItem(List<T> items) {
        assertThat(items).hasSize(1);
        return items.get(0);
    }

    private record SeedChain(String skillName,
                             String teamCode,
                             String mentorLogin,
                             String employeeLogin,
                             String templateName,
                             String versionTitle,
                             String contentFolderKey,
                             String topicName,
                             String assessmentTitle,
                             int level,
                             int period,
                             int planYear,
                             String hoursPerWeek) {
    }
}
