package org.santayn.skillcheck.config;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.models.department.Department;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionOption;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.role.Permission;
import org.santayn.skillcheck.models.role.Role;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.santayn.skillcheck.models.mentor.MentoringLoadType;
import org.santayn.skillcheck.models.assessment.Assessment;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.models.user.User;
import org.santayn.skillcheck.repository.DepartmentRepository;
import org.santayn.skillcheck.repository.DepartmentSkillRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.PermissionRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.RoleRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.MentoringLoadTypeRepository;
import org.santayn.skillcheck.repository.UserRepository;
import org.santayn.skillcheck.service.CourseService;
import org.santayn.skillcheck.service.DepartmentSkillService;
import org.santayn.skillcheck.service.ArticleService;
import org.santayn.skillcheck.service.ArticleAssessmentLinkService;
import org.santayn.skillcheck.service.MembershipService;
import org.santayn.skillcheck.service.QuestionService;
import org.santayn.skillcheck.service.MentoringService;
import org.santayn.skillcheck.service.AssessmentService;
import org.santayn.skillcheck.service.TopicService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.data-loader.enabled", havingValue = "true")
public class DataLoader implements CommandLineRunner {

    private static final int MEMBERSHIP_ROLE_MENTOR = 1;
    private static final int MEMBERSHIP_ROLE_EMPLOYEE = 1;
    private static final int ACTIVE_STATUS = 1;

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final PersonRepository personRepository;
    private final DepartmentRepository departmentRepository;
    private final TeamRepository teamRepository;
    private final SkillRepository skillRepository;
    private final DepartmentSkillRepository departmentSkillRepository;
    private final MentoringLoadTypeRepository mentoringLoadTypeRepository;
    private final QuestionRepository questionRepository;
    private final MembershipService membershipService;
    private final DepartmentSkillService departmentSkillService;
    private final CourseService courseService;
    private final ArticleService articleService;
    private final ArticleAssessmentLinkService articleAssessmentLinkService;
    private final TopicService topicService;
    private final QuestionService questionService;
    private final AssessmentService assessmentService;
    private final MentoringService mentoringService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        createRoleIfNotExists("USER", "Default authenticated user");
        createRoleIfNotExists("EMPLOYEE", "Employee");
        createRoleIfNotExists("MENTOR", "Mentor");
        createRoleIfNotExists("ADMIN", "Administrator");

        createPermissionIfNotExists("users.read", "Read users");
        createPermissionIfNotExists("users.write", "Manage users");
        createPermissionIfNotExists("roles.manage", "Manage roles and permissions");
        createPermissionIfNotExists("people.read", "Read people");
        createPermissionIfNotExists("people.write", "Manage people");
        createPermissionIfNotExists("org.manage", "Manage departments, teams, skills and memberships");
        createPermissionIfNotExists("courses.manage", "Manage course templates, versions and articles");
        createPermissionIfNotExists("mentoring.manage", "Manage mentoring assignments and enrollments");
        createPermissionIfNotExists("assessments.manage", "Manage assessments and assignments");
        createPermissionIfNotExists("questions.manage", "Manage assessment questions and options");
        createPermissionIfNotExists("assessments.take", "Take assigned assessments");
        createPermissionIfNotExists("articles.read", "Read assigned articles");
        createPermissionIfNotExists("ai.usage.read", "View AI usage reports");
        createPermissionIfNotExists("ai.settings.manage", "Choose AI engines (external API or own models)");

        createMentoringLoadTypeIfNotExists("Theory", "Theory sessions");
        createMentoringLoadTypeIfNotExists("Practice", "Practice sessions");
        createMentoringLoadTypeIfNotExists("Workshop", "Workshop sessions");

        assignPermissions("ADMIN",
                "users.read",
                "users.write",
                "roles.manage",
                "people.read",
                "people.write",
                "org.manage",
                "courses.manage",
                "mentoring.manage",
                "assessments.manage",
                "questions.manage",
                "assessments.take",
                "articles.read",
                "ai.usage.read",
                "ai.settings.manage"
        );
        assignPermissions("MENTOR",
                "people.read",
                "people.write",
                "org.manage",
                "courses.manage",
                "mentoring.manage",
                "assessments.manage",
                "questions.manage",
                "articles.read"
        );
        assignPermissions("EMPLOYEE", "assessments.take", "articles.read");

        createUserIfNotExists("employee", "employee1", "Employee", "User", "employee@example.local", "+10000000001", "EMPLOYEE");
        createUserIfNotExists("employee2", "employee2", "Employee", "Second", "employee2@example.local", "+10000000004", "EMPLOYEE");
        createUserIfNotExists("employee3", "employee3", "Employee", "Third", "employee3@example.local", "+10000000006", "EMPLOYEE");
        createUserIfNotExists("mentor", "mentor1", "Mentor", "User", "mentor@example.local", "+10000000002", "MENTOR");
        createUserIfNotExists("mentor2", "mentor2", "Mentor", "Second", "mentor2@example.local", "+10000000005", "MENTOR");
        createUserIfNotExists("mentor3", "mentor3", "Mentor", "Third", "mentor3@example.local", "+10000000007", "MENTOR");
        createUserIfNotExists("admin", "admin123", "Admin", "User", "admin@example.local", "+10000000003", "ADMIN");

        seedOrgDefaults();
    }

    private void createRoleIfNotExists(String roleName, String description) {
        String normalized = roleName.trim().toUpperCase(Locale.ROOT);
        if (roleRepository.findByName(normalized).isEmpty()) {
            Role role = new Role();
            role.setName(normalized);
            role.setDescription(description);
            roleRepository.save(role);
        }
    }

    private void createPermissionIfNotExists(String permissionName, String description) {
        String normalized = permissionName.trim().toLowerCase(Locale.ROOT);
        if (permissionRepository.findByName(normalized).isEmpty()) {
            Permission permission = new Permission();
            permission.setName(normalized);
            permission.setDescription(description);
            permissionRepository.save(permission);
        }
    }

    private void createMentoringLoadTypeIfNotExists(String name, String description) {
        String normalized = name.trim();
        if (mentoringLoadTypeRepository.findByName(normalized).isEmpty()) {
            MentoringLoadType loadType = new MentoringLoadType();
            loadType.setName(normalized);
            loadType.setDescription(description);
            mentoringLoadTypeRepository.save(loadType);
        }
    }

    private void seedOrgDefaults() {
        Department softwareEngineering = createDepartmentIfNotExists(
                "PI",
                "Software Engineering",
                "Seed department for core org flows."
        );
        Department informationSystems = createDepartmentIfNotExists(
                "IS",
                "Information Systems",
                "Seed department with a separate team and skill mapping."
        );
        Department appliedAi = createDepartmentIfNotExists(
                "AI",
                "Applied AI",
                "Seed department for a third org branch."
        );

        Team team201 = createTeamIfNotExists("PI-201", "PI-201", softwareEngineering.getId());
        Team team202 = createTeamIfNotExists("PI-202", "PI-202", softwareEngineering.getId());
        Team team301 = createTeamIfNotExists("IS-301", "IS-301", informationSystems.getId());
        createTeamIfNotExists("AI-401", "AI-401", appliedAi.getId());

        Skill informatics = createSkillIfNotExists(
                "Informatics",
                "Seed skill for introductory computer science content."
        );
        Skill databases = createSkillIfNotExists(
                "Databases",
                "Seed skill for relational database content."
        );
        Skill algorithms = createSkillIfNotExists(
                "Algorithms",
                "Seed skill for algorithmic thinking and complexity."
        );

        ensureDepartmentSkill(softwareEngineering.getId(), informatics.getId());
        ensureDepartmentSkill(softwareEngineering.getId(), databases.getId());
        ensureDepartmentSkill(informationSystems.getId(), databases.getId());
        ensureDepartmentSkill(informationSystems.getId(), algorithms.getId());
        ensureDepartmentSkill(appliedAi.getId(), informatics.getId());
        ensureDepartmentSkill(appliedAi.getId(), algorithms.getId());

        User mentor1 = requireUser("mentor");
        User mentor2 = requireUser("mentor2");
        User mentor3 = requireUser("mentor3");
        User employee1 = requireUser("employee");
        User employee2 = requireUser("employee2");
        User employee3 = requireUser("employee3");

        SkillMembership mentorInformatics = ensureSkillMembership(
                informatics.getId(),
                mentor1.getPersonId(),
                MEMBERSHIP_ROLE_MENTOR,
                "Seed mentor assignment for Informatics."
        );
        SkillMembership mentorDatabases = ensureSkillMembership(
                databases.getId(),
                mentor2.getPersonId(),
                MEMBERSHIP_ROLE_MENTOR,
                "Seed mentor assignment for Databases."
        );
        SkillMembership mentorAlgorithms = ensureSkillMembership(
                algorithms.getId(),
                mentor3.getPersonId(),
                MEMBERSHIP_ROLE_MENTOR,
                "Seed mentor assignment for Algorithms."
        );

        TeamMembership employeeTeam201 = ensureTeamMembership(
                team201.getId(),
                employee1.getPersonId(),
                MEMBERSHIP_ROLE_EMPLOYEE,
                "Seed team membership for PI-201."
        );
        TeamMembership employeeTeam202 = ensureTeamMembership(
                team202.getId(),
                employee2.getPersonId(),
                MEMBERSHIP_ROLE_EMPLOYEE,
                "Seed team membership for PI-202."
        );
        TeamMembership employeeTeam301 = ensureTeamMembership(
                team301.getId(),
                employee3.getPersonId(),
                MEMBERSHIP_ROLE_EMPLOYEE,
                "Seed team membership for IS-301."
        );

        MentoringLoadType defaultLoadType = ensureMentoringLoadType(
                "Main workload",
                "System load type for seeded assignments."
        );

        ensureSkillLoadType(mentorInformatics.getId(), defaultLoadType.getId());
        ensureSkillLoadType(mentorDatabases.getId(), defaultLoadType.getId());
        ensureSkillLoadType(mentorAlgorithms.getId(), defaultLoadType.getId());

        retireSeedSkillMembershipIfExists(
                databases.getId(),
                mentor1.getPersonId(),
                "Seed mentor assignment for Databases."
        );
        retireSeedSkillMembershipIfExists(
                informatics.getId(),
                mentor2.getPersonId(),
                "Seed secondary mentor assignment for Informatics."
        );

        seedMentoringFlow(
                informatics,
                mentorInformatics,
                employeeTeam201,
                defaultLoadType,
                "Seed Informatics Template",
                "Seed Informatics Version",
                "Seed Informatics Article",
                "seed-informatics-article",
                "Seed Informatics Topic",
                "Seed Informatics Assessment",
                "Seed informatics assessment.",
                "What does CPU stand for?",
                "Central Processing Unit",
                "Which device stores data permanently?",
                "RAM",
                "SSD",
                "CPU",
                team201.getId(),
                1,
                1,
                2026,
                "2.00"
        );

        seedMentoringFlow(
                databases,
                mentorDatabases,
                employeeTeam202,
                defaultLoadType,
                "Seed Databases Template",
                "Seed Databases Version",
                "Seed Databases Article",
                "seed-databases-article",
                "Seed Databases Topic",
                "Seed Databases Assessment",
                "Seed databases assessment.",
                "What does SQL stand for?",
                "Structured Query Language",
                "Which command reads rows from a table?",
                "INSERT",
                "SELECT",
                "DELETE",
                team202.getId(),
                1,
                2,
                2026,
                "2.50"
        );

        seedMentoringFlow(
                algorithms,
                mentorAlgorithms,
                employeeTeam301,
                defaultLoadType,
                "Seed Algorithms Template",
                "Seed Algorithms Version",
                "Seed Algorithms Article",
                "seed-algorithms-article",
                "Seed Algorithms Topic",
                "Seed Algorithms Assessment",
                "Seed algorithms assessment.",
                "What is the complexity of binary search?",
                "O(log n)",
                "Which structure follows FIFO?",
                "Stack",
                "Queue",
                "Tree",
                team301.getId(),
                2,
                1,
                2026,
                "3.00"
        );
    }

    private void seedMentoringFlow(Skill skill,
                                  SkillMembership skillMembership,
                                  TeamMembership employeeMembership,
                                  MentoringLoadType loadType,
                                  String templateName,
                                  String versionTitle,
                                  String articleTitle,
                                  String contentFolderKey,
                                  String topicName,
                                  String assessmentTitle,
                                  String assessmentDescription,
                                  String textQuestionText,
                                  String textCorrectAnswer,
                                  String singleQuestionText,
                                  String wrongOptionOne,
                                  String correctOption,
                                  String wrongOptionTwo,
                                  Integer teamId,
                                  int level,
                                  int period,
                                  int planYear,
                                  String hoursPerWeek) {
        CourseTemplate template = ensureCourseTemplate(
                skill.getId(),
                skillMembership.getPersonId(),
                templateName,
                true
        );
        CourseVersion version = ensureCourseVersion(
                template.getId(),
                1,
                versionTitle,
                assessmentDescription,
                skillMembership.getPersonId(),
                "Seed published version."
        );
        Article article = ensureArticle(
                skill.getId(),
                skillMembership.getId(),
                version.getId(),
                101,
                articleTitle,
                assessmentDescription,
                contentFolderKey
        );
        Topic topic = ensureTopic(
                skill.getId(),
                article.getId(),
                skillMembership.getId(),
                101,
                topicName,
                "Seed topic for question selection rules."
        );

        Question singleAnswerQuestion = ensureTopicQuestion(
                article.getId(),
                topic.getId(),
                QuestionTypeSupport.TYPE_SINGLE,
                101,
                singleQuestionText,
                null,
                List.of()
        );
        ensureQuestionOption(singleAnswerQuestion.getId(), 1, wrongOptionOne, false);
        ensureQuestionOption(singleAnswerQuestion.getId(), 2, correctOption, true);
        ensureQuestionOption(singleAnswerQuestion.getId(), 3, wrongOptionTwo, false);

        Question multipleAnswerQuestion = ensureTopicQuestion(
                article.getId(),
                topic.getId(),
                QuestionTypeSupport.TYPE_MULTIPLE,
                102,
                "Выберите два верных утверждения по теме «" + topicName + "».",
                null,
                List.of()
        );
        ensureQuestionOption(multipleAnswerQuestion.getId(), 1, "Материал темы относится к выбранному навыку.", true);
        ensureQuestionOption(multipleAnswerQuestion.getId(), 2, "Ассессмент проверяет знания по материалу темы.", true);
        ensureQuestionOption(multipleAnswerQuestion.getId(), 3, "Тема не связана со статьёй курса.", false);
        ensureQuestionOption(multipleAnswerQuestion.getId(), 4, "Любой ответ в ассессменте всегда считается верным.", false);

        ensureTopicQuestion(
                article.getId(),
                topic.getId(),
                QuestionTypeSupport.TYPE_MATCHING,
                103,
                "Соотнесите элементы колонки А с элементами колонки Б по теме «" + topicName + "».",
                null,
                List.of(
                        new QuestionTypeSupport.MatchingPair(1, "Статья", "Учебный материал"),
                        new QuestionTypeSupport.MatchingPair(2, "Тема", "Раздел статьи"),
                        new QuestionTypeSupport.MatchingPair(3, "Ассессмент", "Проверка знаний")
                )
        );

        ensureTopicQuestion(
                article.getId(),
                topic.getId(),
                QuestionTypeSupport.TYPE_TEXT,
                104,
                textQuestionText,
                textCorrectAnswer,
                List.of()
        );

        Assessment assessment = ensureAssessment(
                assessmentTitle,
                assessmentDescription,
                LocalTime.of(0, 20),
                2,
                4,
                List.of(new AssessmentService.SelectionRuleInput(
                        null,
                        topic.getId(),
                        4,
                        1,
                        1,
                        1,
                        1,
                        1
                ))
        );

        articleService.updateLinkedAssessment(article.getId(), assessment.getId());
        articleAssessmentLinkService.replaceArticleAssessments(article.getId(), List.of(assessment.getId()));

        MentoringAssignment assignment = ensureMentoringAssignment(
                skillMembership.getId(),
                teamId,
                loadType.getId(),
                version.getId(),
                period,
                level,
                planYear,
                new BigDecimal(hoursPerWeek),
                "Seed mentoring assignment."
        );
        ensureMentoringAssignmentEnrollment(assignment.getId(), employeeMembership.getId());
        ensureArticleAssignment(assignment.getId(), article.getId());
    }

    private Department createDepartmentIfNotExists(String code, String name, String description) {
        return departmentRepository.findByCode(code)
                .orElseGet(() -> {
                    Department department = new Department();
                    department.setCode(code);
                    department.setName(name);
                    department.setDescription(description);
                    return departmentRepository.save(department);
                });
    }

    private Team createTeamIfNotExists(String code, String name, Integer departmentId) {
        return teamRepository.findByCode(code)
                .orElseGet(() -> {
                    Team team = new Team();
                    team.setCode(code);
                    team.setName(name);
                    team.setDepartmentId(departmentId);
                    return teamRepository.save(team);
                });
    }

    private Skill createSkillIfNotExists(String name, String description) {
        return skillRepository.findByName(name)
                .orElseGet(() -> {
                    Skill skill = new Skill();
                    skill.setName(name);
                    skill.setDescription(description);
                    return skillRepository.save(skill);
                });
    }

    private void ensureDepartmentSkill(Integer departmentId, Integer skillId) {
        if (!departmentSkillRepository.existsByDepartmentIdAndSkillId(departmentId, skillId)) {
            departmentSkillService.link(departmentId, skillId);
        }
    }

    private SkillMembership ensureSkillMembership(Integer skillId, Integer personId, int role, String notes) {
        return membershipService.skillMembers(skillId, personId, null, true)
                .stream()
                .filter(membership -> membership.getRole() == role)
                .findFirst()
                .orElseGet(() -> membershipService.addSkillMember(skillId, personId, role, notes));
    }

    private TeamMembership ensureTeamMembership(Integer teamId, Integer personId, int role, String notes) {
        return membershipService.teamMembers(teamId, personId, null, true)
                .stream()
                .filter(membership -> membership.getRole() == role)
                .findFirst()
                .orElseGet(() -> membershipService.addTeamMember(teamId, personId, role, notes));
    }

    private MentoringLoadType ensureMentoringLoadType(String name, String description) {
        return mentoringLoadTypeRepository.findByName(name)
                .orElseGet(() -> {
                    MentoringLoadType loadType = new MentoringLoadType();
                    loadType.setName(name);
                    loadType.setDescription(description);
                    return mentoringLoadTypeRepository.save(loadType);
                });
    }

    private void ensureSkillLoadType(Integer skillMembershipId, Integer loadTypeId) {
        mentoringService.addSkillLoadType(
                skillMembershipId,
                loadTypeId,
                "Seed allowed load type for skill membership."
        );
    }

    private void retireSeedSkillMembershipIfExists(Integer skillId, Integer personId, String seedNotes) {
        membershipService.skillMembers(skillId, personId, null, true)
                .stream()
                .filter(membership -> membership.getRole() == MEMBERSHIP_ROLE_MENTOR)
                .filter(membership -> seedNotes.equals(membership.getNotes()))
                .forEach(membership -> {
                    mentoringService.findSkillLoadTypes(membership.getId(), null)
                            .forEach(loadType -> mentoringService.updateSkillLoadTypeStatus(loadType.getId(), 3));
                    membershipService.updateSkillMembership(
                            membership.getId(),
                            3,
                            "Retired obsolete seed mentor skill assignment."
                    );
                });
    }

    private CourseTemplate ensureCourseTemplate(Integer skillId,
                                                Integer authorPersonId,
                                                String name,
                                                boolean publicVisible) {
        CourseTemplate existing = courseService.findTemplates(skillId, authorPersonId, false)
                .stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElse(null);

        if (existing == null) {
            existing = courseService.findTemplates(skillId, null, false)
                    .stream()
                    .filter(item -> name.equals(item.getName()))
                    .findFirst()
                    .orElse(null);
        }

        if (existing == null) {
            return courseService.createTemplate(skillId, authorPersonId, name, publicVisible);
        }

        if (!Objects.equals(existing.getAuthorPersonId(), authorPersonId)
                || existing.isPublicVisible() != publicVisible) {
            return courseService.updateTemplate(existing.getId(), skillId, authorPersonId, name, publicVisible);
        }

        return existing;
    }

    private CourseVersion ensureCourseVersion(Integer courseTemplateId,
                                              int versionNumber,
                                              String title,
                                              String description,
                                              Integer createdByPersonId,
                                              String changeNotes) {
        CourseVersion version = courseService.findVersions(courseTemplateId)
                .stream()
                .filter(item -> item.getVersionNumber() == versionNumber)
                .findFirst()
                .orElseGet(() -> courseService.createVersion(
                        courseTemplateId,
                        versionNumber,
                        title,
                        description,
                        createdByPersonId,
                        true,
                        createdByPersonId,
                        changeNotes
                ));

        if (!title.equals(version.getTitle())
                || !Objects.equals(description, version.getDescription())
                || !Objects.equals(createdByPersonId, version.getCreatedByPersonId())
                || !Objects.equals(changeNotes, version.getChangeNotes())) {
            version = courseService.updateVersion(
                    version.getId(),
                    versionNumber,
                    title,
                    description,
                    createdByPersonId,
                    changeNotes
            );
        }

        if (!version.isPublished()) {
            version = courseService.publishVersion(version.getId(), createdByPersonId);
        } else if (!Objects.equals(version.getPublishedByPersonId(), createdByPersonId)) {
            version = courseService.publishVersion(version.getId(), createdByPersonId);
        }
        return version;
    }

    private Article ensureArticle(Integer skillId,
                                  Integer skillMembershipId,
                                  Integer courseVersionId,
                                  int ordinal,
                                  String title,
                                  String description,
                                  String contentFolderKey) {
        Article existing = articleService.findAll(null, skillMembershipId, null)
                .stream()
                .filter(item -> contentFolderKey.equals(item.getContentFolderKey()))
                .findFirst()
                .orElse(null);

        if (existing == null) {
            existing = articleService.findAll(null, null, courseVersionId)
                    .stream()
                    .filter(item -> contentFolderKey.equals(item.getContentFolderKey()))
                    .findFirst()
                    .orElse(null);
        }

        if (existing == null) {
            return articleService.create(
                    skillId,
                    skillMembershipId,
                    courseVersionId,
                    ordinal,
                    title,
                    description,
                    contentFolderKey,
                    null,
                    true
            );
        }

        if (!Objects.equals(existing.getSkillId(), skillId)
                || !Objects.equals(existing.getSkillMembershipId(), skillMembershipId)
                || !Objects.equals(existing.getCourseVersionId(), courseVersionId)
                || existing.getOrdinal() != ordinal
                || !title.equals(existing.getTitle())
                || !Objects.equals(description, existing.getDescription())
                || !existing.isPublicVisible()) {
            return articleService.update(
                    existing.getId(),
                    skillId,
                    skillMembershipId,
                    courseVersionId,
                    ordinal,
                    title,
                    description,
                    contentFolderKey,
                    existing.getLinkedAssessmentId(),
                    true
            );
        }

        return existing;
    }

    private Topic ensureTopic(Integer skillId,
                              Integer courseArticleId,
                              Integer skillMembershipId,
                              int ordinal,
                              String name,
                              String description) {
        Topic existing = topicService.findAll(null, courseArticleId, null)
                .stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElse(null);

        if (existing == null) {
            existing = topicService.findAll(null, null, skillMembershipId)
                    .stream()
                    .filter(item -> name.equals(item.getName()))
                    .findFirst()
                    .orElse(null);
        }

        if (existing == null) {
            return topicService.create(
                    skillId,
                    courseArticleId,
                    skillMembershipId,
                    ordinal,
                    name,
                    description
            );
        }

        if (!Objects.equals(existing.getSkillId(), skillId)
                || !Objects.equals(existing.getCourseArticleId(), courseArticleId)
                || !Objects.equals(existing.getSkillMembershipId(), skillMembershipId)
                || existing.getOrdinal() != ordinal
                || !Objects.equals(description, existing.getDescription())) {
            return topicService.update(
                    existing.getId(),
                    skillId,
                    courseArticleId,
                    skillMembershipId,
                    ordinal,
                    name,
                    description
            );
        }

        return existing;
    }

    private Question ensureTopicQuestion(Integer courseArticleId,
                                         Integer topicId,
                                         int type,
                                         int ordinal,
                                         String questionText,
                                         String correctAnswer,
                                         List<QuestionTypeSupport.MatchingPair> matchingPairs) {
        Question existing = questionService.findAll(null, topicId)
                .stream()
                .filter(item -> questionText.equals(item.getQuestion()))
                .findFirst()
                .orElse(null);

        freeQuestionOrdinal(topicId, ordinal, existing == null ? null : existing.getId());

        if (existing == null) {
            return questionService.create(
                    null,
                    courseArticleId,
                    topicId,
                    type,
                    questionText,
                    BigDecimal.ONE,
                    ordinal,
                    correctAnswer,
                    matchingPairs
            );
        }

        return questionService.update(
                existing.getId(),
                courseArticleId,
                topicId,
                type,
                questionText,
                existing.getPoints() == null ? BigDecimal.ONE : existing.getPoints(),
                ordinal,
                correctAnswer,
                matchingPairs,
                true
        );
    }


    private void freeQuestionOrdinal(Integer topicId, int ordinal, Long excludedQuestionId) {
        List<Question> questions = questionService.findAll(null, topicId);
        Question conflict = questions.stream()
                .filter(item -> item.getOrdinal() == ordinal)
                .filter(item -> excludedQuestionId == null || !excludedQuestionId.equals(item.getId()))
                .findFirst()
                .orElse(null);
        if (conflict == null) {
            return;
        }

        int maxOrdinal = questions.stream()
                .mapToInt(Question::getOrdinal)
                .max()
                .orElse(ordinal);
        conflict.setOrdinal(maxOrdinal + 100);
        questionRepository.save(conflict);
        questionRepository.flush();
    }

    private QuestionOption ensureQuestionOption(Long questionId,
                                                int ordinal,
                                                String text,
                                                boolean correct) {
        QuestionOption existing = questionService.findOptions(questionId)
                .stream()
                .filter(option -> option.getOrdinal() == ordinal)
                .findFirst()
                .orElse(null);

        if (existing == null) {
            return questionService.addOption(questionId, text, ordinal, correct);
        }

        if (!text.equals(existing.getText()) || existing.isCorrect() != correct) {
            return questionService.updateOption(existing.getId(), text, ordinal, correct);
        }
        return existing;
    }

    private Assessment ensureAssessment(String title,
                            String description,
                            LocalTime duration,
                            int attemptsAllowed,
                            int questionCount,
                            List<AssessmentService.SelectionRuleInput> selectionRules) {
        Assessment existing = assessmentService.findAll()
                .stream()
                .filter(item -> title.equals(item.getTitle()))
                .findFirst()
                .orElse(null);

        if (existing == null) {
            return assessmentService.create(title, description, duration, attemptsAllowed, questionCount, selectionRules);
        }

        assessmentService.replaceSelectionRules(existing.getId(), selectionRules);

        return assessmentService.update(
                existing.getId(),
                title,
                description,
                duration,
                attemptsAllowed,
                questionCount
        );
    }

    private MentoringAssignment ensureMentoringAssignment(Integer skillMembershipId,
                                                        Integer teamId,
                                                        Integer loadTypeId,
                                                        Integer courseVersionId,
                                                        int period,
                                                        Integer level,
                                                        int planYear,
                                                        BigDecimal hoursPerWeek,
                                                        String notes) {
        MentoringAssignment existing = mentoringService.findAssignments(
                        teamId,
                        skillMembershipId,
                        courseVersionId,
                        null,
                        loadTypeId,
                        level,
                        period,
                        planYear,
                        null
                )
                .stream()
                .findFirst()
                .orElse(null);

        if (existing == null) {
            Integer skillId = membershipService.getSkillMembership(skillMembershipId).getSkillId();
            existing = mentoringService.findAssignments(
                            teamId,
                            null,
                            courseVersionId,
                            null,
                            loadTypeId,
                            level,
                            period,
                            planYear,
                            null
                    )
                    .stream()
                    .filter(assignment -> skillId.equals(
                            membershipService.getSkillMembership(assignment.getSkillMembershipId()).getSkillId()
                    ))
                    .findFirst()
                    .orElse(null);
        }

        if (existing == null) {
            return mentoringService.createAssignment(
                    skillMembershipId,
                    teamId,
                    loadTypeId,
                    courseVersionId,
                    period,
                    level,
                    planYear,
                    hoursPerWeek,
                    ACTIVE_STATUS,
                    notes
            );
        }

        if (!Objects.equals(existing.getSkillMembershipId(), skillMembershipId)
                || !Objects.equals(existing.getTeamId(), teamId)
                || !Objects.equals(existing.getLoadTypeId(), loadTypeId)
                || !Objects.equals(existing.getCourseVersionId(), courseVersionId)
                || existing.getPeriod() != period
                || !Objects.equals(existing.getLevel(), level)
                || existing.getPlanYear() != planYear
                || existing.getHoursPerWeek().compareTo(hoursPerWeek) != 0
                || existing.getStatus() != ACTIVE_STATUS
                || !Objects.equals(existing.getNotes(), notes)) {
            return mentoringService.updateAssignment(
                    existing.getId(),
                    skillMembershipId,
                    teamId,
                    loadTypeId,
                    courseVersionId,
                    period,
                    level,
                    planYear,
                    hoursPerWeek,
                    ACTIVE_STATUS,
                    notes
            );
        }

        return existing;
    }

    private MentoringAssignmentEnrollment ensureMentoringAssignmentEnrollment(Integer mentoringAssignmentId,
                                                                            Integer teamMembershipId) {
        return mentoringService.findEnrollments(mentoringAssignmentId, teamMembershipId, null, null)
                .stream()
                .findFirst()
                .orElseGet(() -> mentoringService.enroll(mentoringAssignmentId, teamMembershipId, ACTIVE_STATUS));
    }

    private void ensureArticleAssignment(Integer mentoringAssignmentId, Integer articleId) {
        Instant availableFromUtc = Instant.now().minus(7, ChronoUnit.DAYS);
        Instant dueToUtc = Instant.now().plus(120, ChronoUnit.DAYS);

        if (mentoringService.findArticleAssignments(mentoringAssignmentId, articleId).isEmpty()) {
            mentoringService.assignArticle(
                    mentoringAssignmentId,
                    articleId,
                    availableFromUtc,
                    dueToUtc,
                    null,
                    true,
                    0,
                    ACTIVE_STATUS
            );
        }
    }

    private void assignPermissions(String roleName, String... permissionNames) {
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Seed role was not created: " + roleName));

        for (String permissionName : permissionNames) {
            Permission permission = permissionRepository.findByName(permissionName)
                    .orElseThrow(() -> new IllegalStateException("Seed permission was not created: " + permissionName));
            role.getPermissions().add(permission);
        }
    }

    private void createUserIfNotExists(String login,
                                       String password,
                                       String firstName,
                                       String lastName,
                                       String email,
                                       String phone,
                                       String roleName) {
        String normalizedLogin = login.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByLogin(normalizedLogin)) {
            return;
        }

        Person person = new Person();
        person.setFirstName(firstName);
        person.setLastName(lastName);
        person.setDateOfBirth(LocalDate.of(2000, 1, 1));
        person.setEmail(email);
        person.setPhone(phone);
        person = personRepository.save(person);

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Seed role was not created: " + roleName));

        User user = new User();
        user.setLogin(normalizedLogin);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setActive(true);
        user.setPersonId(person.getId());
        user.getRoles().add(role);
        userRepository.save(user);
    }

    private User requireUser(String login) {
        return userRepository.findByLogin(login)
                .orElseThrow(() -> new IllegalStateException("Seed user was not created: " + login));
    }
}
