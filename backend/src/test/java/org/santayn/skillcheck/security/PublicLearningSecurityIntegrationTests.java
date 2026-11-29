package org.santayn.skillcheck.security;

import org.junit.jupiter.api.Test;
import org.santayn.skillcheck.models.department.Department;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.mentor.MentoringLoadType;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.models.user.User;
import org.santayn.skillcheck.repository.DepartmentRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.MentoringLoadTypeRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicLearningSecurityIntegrationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PersonRepository personRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private TeamMembershipRepository teamMembershipRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillMembershipRepository skillMembershipRepository;
    @Autowired private MentoringLoadTypeRepository mentoringLoadTypeRepository;
    @Autowired private MentoringAssignmentRepository mentoringAssignmentRepository;
    @Autowired private AssessmentRepository assessmentRepository;
    @Autowired private AssessmentAssignmentRepository assessmentAssignmentRepository;
    @Autowired private AssessmentAttemptRepository assessmentAttemptRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private QuestionResponseRepository questionResponseRepository;

    @Test
    void getAssessmentMetadataDoesNotCreateOrResumeAttempt() throws Exception {
        String suffix = uniqueSuffix();
        Person employee = person("Employee", suffix);
        saveUser("employee-" + suffix, employee);
        MentoringAssignment mentoringAssignment = mentoringAssignmentFor(employee, suffix);
        org.santayn.skillcheck.models.assessment.Assessment assessment = test(2, suffix);
        AssessmentAssignment assignment = assignment(assessment, mentoringAssignment.getId());

        mockMvc.perform(get("/api/v1/public/learning/assessments/{assessmentId}", assessment.getId())
                        .with(user("employee-" + suffix).roles("EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value(assignment.getId()))
                .andExpect(jsonPath("$.attemptsRemaining").value(2))
                .andExpect(jsonPath("$.canResume").value(false));

        assertThat(assessmentAttemptRepository.count()).isZero();
    }

    @Test
    void employeeCannotSubmitOrCompleteForeignAttempt() throws Exception {
        String suffix = uniqueSuffix();
        Person currentEmployee = person("Current", suffix);
        saveUser("employee-" + suffix, currentEmployee);
        Person foreignEmployee = person("Foreign", suffix);
        org.santayn.skillcheck.models.assessment.Assessment assessment = test(1, suffix);
        AssessmentAssignment assignment = assignment(assessment, null);
        AssessmentAttempt foreignAttempt = new AssessmentAttempt();
        foreignAttempt.setAssessmentAssignmentId(assignment.getId());
        foreignAttempt.setPersonId(foreignEmployee.getId());
        foreignAttempt.setOrdinal(1);
        foreignAttempt.setStatus(1);
        foreignAttempt = assessmentAttemptRepository.saveAndFlush(foreignAttempt);

        mockMvc.perform(post("/api/v1/public/learning/attempts/{attemptId}/submit", foreignAttempt.getId())
                        .with(user("employee-" + suffix).roles("EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        assertThat(assessmentAttemptRepository.findById(foreignAttempt.getId()).orElseThrow().getStatus())
                .isEqualTo(1);
    }

    @Test
    void employeeResultDoesNotExposeCorrectAnswer() throws Exception {
        String suffix = uniqueSuffix();
        Person employee = person("Result", suffix);
        saveUser("employee-" + suffix, employee);
        org.santayn.skillcheck.models.assessment.Assessment assessment = test(1, suffix);
        AssessmentAssignment assignment = assignment(assessment, null);

        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setAssessmentAssignmentId(assignment.getId());
        attempt.setPersonId(employee.getId());
        attempt.setOrdinal(1);
        attempt.setStatus(2);
        attempt.setCompletedAt(Instant.now());
        attempt = assessmentAttemptRepository.saveAndFlush(attempt);

        Question question = new Question();
        question.setAssessmentId(assessment.getId());
        question.setType(QuestionTypeSupport.TYPE_TEXT);
        question.setQuestion("Secret question");
        question.setCorrectAnswer("SERVER-ONLY-ANSWER");
        question.setPoints(BigDecimal.ONE);
        question.setOrdinal(1);
        question.setActive(true);
        question = questionRepository.saveAndFlush(question);

        QuestionResponse response = new QuestionResponse();
        response.setAssessmentAttemptId(attempt.getId());
        response.setAssessmentQuestionId(question.getId());
        response.setAnswerText("employee answer");
        response.setCorrect(false);
        response.setAwardedPoints(BigDecimal.ZERO);
        questionResponseRepository.saveAndFlush(response);

        mockMvc.perform(get("/api/v1/results/employee/data")
                        .with(user("employee-" + suffix).roles("EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attempts[0].results[0].questionText").value("Secret question"))
                .andExpect(jsonPath("$.attempts[0].results[0].correctAnswer").doesNotExist());
    }

    private Person person(String name, String suffix) {
        Person person = new Person();
        person.setFirstName(name);
        person.setLastName("User");
        person.setDateOfBirth(LocalDate.of(2000, 1, 1));
        person.setEmail(name.toLowerCase() + "-" + suffix + "@assessment.local");
        person.setPhone("");
        return personRepository.saveAndFlush(person);
    }

    private User saveUser(String login, Person person) {
        User user = new User();
        user.setLogin(login);
        user.setPasswordHash("assessment-password-hash");
        user.setActive(true);
        user.setPersonId(person.getId());
        return userRepository.saveAndFlush(user);
    }

    private MentoringAssignment mentoringAssignmentFor(Person employee, String suffix) {
        Department department = new Department();
        department.setName("Department " + suffix);
        department.setCode("F-" + suffix);
        department = departmentRepository.saveAndFlush(department);

        Team team = new Team();
        team.setName("Team " + suffix);
        team.setCode("G-" + suffix);
        team.setDepartmentId(department.getId());
        team = teamRepository.saveAndFlush(team);

        TeamMembership employeeMembership = new TeamMembership();
        employeeMembership.setTeamId(team.getId());
        employeeMembership.setPersonId(employee.getId());
        employeeMembership.setRole(1);
        employeeMembership.setStatus(1);
        teamMembershipRepository.saveAndFlush(employeeMembership);

        Skill skill = new Skill();
        skill.setName("Skill " + suffix);
        skill = skillRepository.saveAndFlush(skill);

        Person mentor = person("Mentor", suffix);
        SkillMembership mentorMembership = new SkillMembership();
        mentorMembership.setSkillId(skill.getId());
        mentorMembership.setPersonId(mentor.getId());
        mentorMembership.setRole(1);
        mentorMembership.setStatus(1);
        mentorMembership = skillMembershipRepository.saveAndFlush(mentorMembership);

        MentoringLoadType loadType = new MentoringLoadType();
        loadType.setName("Articles " + suffix);
        loadType = mentoringLoadTypeRepository.saveAndFlush(loadType);

        MentoringAssignment mentoringAssignment = new MentoringAssignment();
        mentoringAssignment.setSkillMembershipId(mentorMembership.getId());
        mentoringAssignment.setTeamId(team.getId());
        mentoringAssignment.setLoadTypeId(loadType.getId());
        mentoringAssignment.setPeriod(1);
        mentoringAssignment.setPlanYear(2026);
        mentoringAssignment.setHoursPerWeek(BigDecimal.ONE);
        mentoringAssignment.setStatus(1);
        return mentoringAssignmentRepository.saveAndFlush(mentoringAssignment);
    }

    private org.santayn.skillcheck.models.assessment.Assessment test(int attemptsAllowed, String suffix) {
        org.santayn.skillcheck.models.assessment.Assessment assessment = new org.santayn.skillcheck.models.assessment.Assessment();
        assessment.setTitle("Assessment " + suffix);
        assessment.setAttemptsAllowed(attemptsAllowed);
        assessment.setQuestionCount(1);
        return assessmentRepository.saveAndFlush(assessment);
    }

    private AssessmentAssignment assignment(org.santayn.skillcheck.models.assessment.Assessment assessment, Integer mentoringAssignmentId) {
        AssessmentAssignment assignment = new AssessmentAssignment();
        assignment.setAssessmentId(assessment.getId());
        assignment.setScope(mentoringAssignmentId == null ? 1 : 4);
        assignment.setMentoringAssignmentId(mentoringAssignmentId);
        assignment.setAvailableFromUtc(Instant.now().minusSeconds(60));
        assignment.setAvailableUntilUtc(Instant.now().plusSeconds(3600));
        assignment.setStatus(2);
        return assessmentAssignmentRepository.saveAndFlush(assignment);
    }

    private static String uniqueSuffix() {
        return Long.toUnsignedString(System.nanoTime());
    }
}
