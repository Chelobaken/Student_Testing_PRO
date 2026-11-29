package org.santayn.skillcheck.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;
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
        createRoleIfNotExists("USER", "Пользователь");
        createRoleIfNotExists("EMPLOYEE", "Сотрудник");
        createRoleIfNotExists("MENTOR", "Наставник");
        createRoleIfNotExists("ADMIN", "Администратор");

        createPermissionIfNotExists("users.read", "Просмотр пользователей");
        createPermissionIfNotExists("users.write", "Управление пользователями");
        createPermissionIfNotExists("roles.manage", "Управление ролями и правами");
        createPermissionIfNotExists("people.read", "Просмотр сотрудников");
        createPermissionIfNotExists("people.write", "Управление карточками сотрудников");
        createPermissionIfNotExists("org.manage", "Управление департаментами, командами, навыками и участниками");
        createPermissionIfNotExists("courses.manage", "Управление курсами, версиями и статьями");
        createPermissionIfNotExists("mentoring.manage", "Управление назначениями наставников");
        createPermissionIfNotExists("assessments.manage", "Управление ассессментами и их назначением");
        createPermissionIfNotExists("questions.manage", "Управление вопросами ассессментов");
        createPermissionIfNotExists("assessments.take", "Прохождение назначенных ассессментов");
        createPermissionIfNotExists("articles.read", "Чтение назначенных статей");
        createPermissionIfNotExists("ai.usage.read", "Просмотр расхода ИИ");
        createPermissionIfNotExists("ai.settings.manage", "Выбор движка ИИ (внешний API или собственные модели)");

        createMentoringLoadTypeIfNotExists("Теория", "Теоретические занятия");
        createMentoringLoadTypeIfNotExists("Практика", "Практические занятия");
        createMentoringLoadTypeIfNotExists("Воркшоп", "Воркшопы и разбор кейсов");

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

        createUserIfNotExists("employee", "employee1", "Анна", "Смирнова", "anna.smirnova@example.local", "+70000000001", "EMPLOYEE");
        createUserIfNotExists("employee2", "employee2", "Илья", "Кузнецов", "ilya.kuznetsov@example.local", "+70000000004", "EMPLOYEE");
        createUserIfNotExists("employee3", "employee3", "Мария", "Волкова", "maria.volkova@example.local", "+70000000006", "EMPLOYEE");
        createUserIfNotExists("mentor", "mentor1", "Дмитрий", "Орлов", "dmitry.orlov@example.local", "+70000000002", "MENTOR");
        createUserIfNotExists("mentor2", "mentor2", "Екатерина", "Соколова", "ekaterina.sokolova@example.local", "+70000000005", "MENTOR");
        createUserIfNotExists("mentor3", "mentor3", "Павел", "Морозов", "pavel.morozov@example.local", "+70000000007", "MENTOR");
        createUserIfNotExists("admin", "admin123", "Ольга", "Лебедева", "admin@example.local", "+70000000003", "ADMIN");

        seedDemoOrganization();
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

    /** Демонстрационная компания: три департамента, четыре команды, три навыка с курсами и ассессментами. */
    private void seedDemoOrganization() {
        Department it = createDepartmentIfNotExists(
                "IT",
                "ИТ-департамент",
                "Разработка, инфраструктура и аналитика данных."
        );
        Department customerCare = createDepartmentIfNotExists(
                "CX",
                "Департамент клиентского сервиса",
                "Поддержка клиентов и контроль качества обслуживания."
        );
        Department operations = createDepartmentIfNotExists(
                "OPS",
                "Операционный департамент",
                "HR, онбординг и внутренние процессы компании."
        );

        Team development = createTeamIfNotExists("IT-DEV", "Команда разработки", it.getId());
        Team analytics = createTeamIfNotExists("IT-DATA", "Команда аналитики данных", it.getId());
        Team support = createTeamIfNotExists("CX-SUPPORT", "Команда поддержки клиентов", customerCare.getId());
        createTeamIfNotExists("OPS-HR", "Команда HR и онбординга", operations.getId());

        Skill security = createSkillIfNotExists(
                "Информационная безопасность",
                "Кибергигиена для всех сотрудников: фишинг, пароли, двухфакторная аутентификация."
        );
        Skill sql = createSkillIfNotExists(
                "SQL и анализ данных",
                "Запросы к реляционным базам данных для отчётов и аналитики."
        );
        Skill customerService = createSkillIfNotExists(
                "Клиентский сервис",
                "Стандарты общения с клиентами, работа с возражениями и метрики качества."
        );

        ensureDepartmentSkill(it.getId(), security.getId());
        ensureDepartmentSkill(it.getId(), sql.getId());
        ensureDepartmentSkill(customerCare.getId(), customerService.getId());
        ensureDepartmentSkill(customerCare.getId(), security.getId());
        ensureDepartmentSkill(operations.getId(), security.getId());

        User securityMentor = requireUser("mentor");
        User sqlMentor = requireUser("mentor2");
        User serviceMentor = requireUser("mentor3");

        SkillMembership securityMembership = ensureSkillMembership(
                security.getId(),
                securityMentor.getPersonId(),
                MEMBERSHIP_ROLE_MENTOR,
                "Наставник по информационной безопасности."
        );
        SkillMembership sqlMembership = ensureSkillMembership(
                sql.getId(),
                sqlMentor.getPersonId(),
                MEMBERSHIP_ROLE_MENTOR,
                "Наставник по SQL и анализу данных."
        );
        SkillMembership serviceMembership = ensureSkillMembership(
                customerService.getId(),
                serviceMentor.getPersonId(),
                MEMBERSHIP_ROLE_MENTOR,
                "Наставник по клиентскому сервису."
        );

        TeamMembership developerMembership = ensureTeamMembership(
                development.getId(),
                requireUser("employee").getPersonId(),
                MEMBERSHIP_ROLE_EMPLOYEE,
                "Разработчик."
        );
        TeamMembership analystMembership = ensureTeamMembership(
                analytics.getId(),
                requireUser("employee2").getPersonId(),
                MEMBERSHIP_ROLE_EMPLOYEE,
                "Аналитик данных."
        );
        TeamMembership supportMembership = ensureTeamMembership(
                support.getId(),
                requireUser("employee3").getPersonId(),
                MEMBERSHIP_ROLE_EMPLOYEE,
                "Специалист поддержки."
        );

        MentoringLoadType mainLoadType = ensureMentoringLoadType(
                "Основная нагрузка",
                "Основная нагрузка наставника по навыку."
        );
        ensureSkillLoadType(securityMembership.getId(), mainLoadType.getId());
        ensureSkillLoadType(sqlMembership.getId(), mainLoadType.getId());
        ensureSkillLoadType(serviceMembership.getId(), mainLoadType.getId());

        seedMentoringFlow(new SeedFlow(
                security,
                securityMembership,
                developerMembership,
                development.getId(),
                mainLoadType,
                "Кибергигиена для сотрудников",
                "Кибергигиена — 2026",
                "Базовые правила информационной безопасности для всех сотрудников компании.",
                List.of(
                        new SeedArticle("infosec-phishing", "Фишинг: как распознать опасное письмо",
                                "Признаки фишинга, проверка писем и действия при ошибке."),
                        new SeedArticle("infosec-passwords", "Пароли и двухфакторная аутентификация",
                                "Надёжные пароли, менеджер паролей и второй фактор.")
                ),
                "Фишинг и защита учётных записей",
                "Ассессмент: кибергигиена",
                "Проверка знаний по фишингу, паролям и двухфакторной аутентификации.",
                "Что из перечисленного — главный признак фишингового письма?",
                List.of(
                        new SeedOption("Письмо пришло в рабочее время", false),
                        new SeedOption("Срочная просьба ввести пароль по ссылке", true),
                        new SeedOption("В письме есть подпись отправителя", false)
                ),
                "Выберите правильные действия, если вы ввели пароль на подозрительном сайте.",
                List.of(
                        new SeedOption("Сменить пароль", true),
                        new SeedOption("Сообщить в службу информационной безопасности", true),
                        new SeedOption("Подождать, вдруг ничего не случится", false),
                        new SeedOption("Переслать письмо коллегам для проверки", false)
                ),
                List.of(
                        new QuestionTypeSupport.MatchingPair(1, "Фишинг", "Поддельное письмо от имени доверенного отправителя"),
                        new QuestionTypeSupport.MatchingPair(2, "Вишинг", "Мошеннический телефонный звонок"),
                        new QuestionTypeSupport.MatchingPair(3, "2FA", "Второе подтверждение входа кроме пароля")
                ),
                "Почему нельзя использовать один пароль для работы и личных сайтов?",
                "Утечка пароля с одного сайта откроет доступ ко всем системам с этим паролем.",
                1,
                1,
                2026,
                "2.00"
        ));

        seedMentoringFlow(new SeedFlow(
                sql,
                sqlMembership,
                analystMembership,
                analytics.getId(),
                mainLoadType,
                "SQL для аналитиков",
                "SQL для аналитиков — 2026",
                "Запросы SELECT, фильтрация, агрегация и соединение таблиц для отчётов.",
                List.of(
                        new SeedArticle("sql-select", "Основы SELECT и фильтрация данных",
                                "Структура запроса, условия WHERE и порядок выполнения."),
                        new SeedArticle("sql-aggregation", "Агрегация, группировка и соединения",
                                "COUNT, SUM, AVG, GROUP BY, HAVING и JOIN.")
                ),
                "Запросы SELECT и агрегация",
                "Ассессмент: SQL для отчётов",
                "Проверка навыков составления запросов для аналитических отчётов.",
                "Какая часть запроса отбирает строки до группировки?",
                List.of(
                        new SeedOption("HAVING", false),
                        new SeedOption("WHERE", true),
                        new SeedOption("ORDER BY", false)
                ),
                "Выберите агрегатные функции SQL.",
                List.of(
                        new SeedOption("SUM", true),
                        new SeedOption("COUNT", true),
                        new SeedOption("LIKE", false),
                        new SeedOption("BETWEEN", false)
                ),
                List.of(
                        new QuestionTypeSupport.MatchingPair(1, "GROUP BY", "Разбивает строки на группы"),
                        new QuestionTypeSupport.MatchingPair(2, "HAVING", "Фильтрует группы после агрегации"),
                        new QuestionTypeSupport.MatchingPair(3, "LEFT JOIN", "Сохраняет все строки левой таблицы")
                ),
                "Как проверить, что поле не заполнено?",
                "IS NULL",
                1,
                2,
                2026,
                "2.50"
        ));

        seedMentoringFlow(new SeedFlow(
                customerService,
                serviceMembership,
                supportMembership,
                support.getId(),
                mainLoadType,
                "Стандарты работы с клиентами",
                "Стандарты сервиса — 2026",
                "Первый ответ, тон общения, работа с возражениями и метрики качества сервиса.",
                List.of(
                        new SeedArticle("service-standards", "Стандарты обслуживания и работа с возражениями",
                                "Первый ответ, тон общения, возражения и эскалация."),
                        new SeedArticle("service-metrics", "Метрики качества сервиса: CSAT, NPS, FRT, FCR",
                                "Как измеряют скорость, качество и лояльность.")
                ),
                "Стандарты и метрики сервиса",
                "Ассессмент: клиентский сервис",
                "Проверка знаний стандартов обслуживания и метрик качества.",
                "Какая метрика показывает готовность клиента рекомендовать компанию?",
                List.of(
                        new SeedOption("FRT", false),
                        new SeedOption("NPS", true),
                        new SeedOption("FCR", false)
                ),
                "Что должно быть в хорошем первом ответе клиенту?",
                List.of(
                        new SeedOption("Обращение по имени", true),
                        new SeedOption("Следующий шаг и срок", true),
                        new SeedOption("Внутренние аббревиатуры отдела", false),
                        new SeedOption("Фраза «это не наш отдел»", false)
                ),
                List.of(
                        new QuestionTypeSupport.MatchingPair(1, "CSAT", "Удовлетворённость конкретным обращением"),
                        new QuestionTypeSupport.MatchingPair(2, "FRT", "Скорость первого ответа"),
                        new QuestionTypeSupport.MatchingPair(3, "FCR", "Решение с первого контакта")
                ),
                "Назовите первый шаг при работе с недовольным клиентом.",
                "Выслушать клиента, не перебивая и не споря.",
                2,
                1,
                2026,
                "3.00"
        ));
    }

    private void seedMentoringFlow(SeedFlow flow) {
        Integer skillId = flow.skill().getId();
        SkillMembership skillMembership = flow.skillMembership();
        CourseTemplate template = ensureCourseTemplate(
                skillId,
                skillMembership.getPersonId(),
                flow.templateName(),
                true
        );
        CourseVersion version = ensureCourseVersion(
                template.getId(),
                1,
                flow.versionTitle(),
                flow.versionDescription(),
                skillMembership.getPersonId(),
                "Первая опубликованная версия курса."
        );

        List<Article> articles = new ArrayList<>();
        int ordinal = 1;
        for (SeedArticle seed : flow.articles()) {
            articles.add(ensureArticle(
                    skillId,
                    skillMembership.getId(),
                    version.getId(),
                    ordinal++,
                    seed.title(),
                    seed.description(),
                    seed.key(),
                    readSeedArticle(seed.key())
            ));
        }
        Article firstArticle = articles.get(0);

        Topic topic = ensureTopic(
                skillId,
                firstArticle.getId(),
                skillMembership.getId(),
                1,
                flow.topicName(),
                "Банк вопросов для ассессмента «" + flow.assessmentTitle() + "»."
        );

        Question single = ensureTopicQuestion(
                firstArticle.getId(), topic.getId(), QuestionTypeSupport.TYPE_SINGLE, 1,
                flow.singleQuestion(), null, List.of());
        addOptions(single, flow.singleOptions());

        Question multiple = ensureTopicQuestion(
                firstArticle.getId(), topic.getId(), QuestionTypeSupport.TYPE_MULTIPLE, 2,
                flow.multipleQuestion(), null, List.of());
        addOptions(multiple, flow.multipleOptions());

        ensureTopicQuestion(
                firstArticle.getId(), topic.getId(), QuestionTypeSupport.TYPE_MATCHING, 3,
                "Соотнесите термины и определения по теме «" + flow.topicName() + "».",
                null, flow.matchingPairs());

        ensureTopicQuestion(
                firstArticle.getId(), topic.getId(), QuestionTypeSupport.TYPE_TEXT, 4,
                flow.textQuestion(), flow.textAnswer(), List.of());

        Assessment assessment = ensureAssessment(
                flow.assessmentTitle(),
                flow.assessmentDescription(),
                LocalTime.of(0, 20),
                2,
                4,
                List.of(new AssessmentService.SelectionRuleInput(null, topic.getId(), 4, 1, 1, 1, 1, 1))
        );

        articleService.updateLinkedAssessment(firstArticle.getId(), assessment.getId());
        articleAssessmentLinkService.replaceArticleAssessments(firstArticle.getId(), List.of(assessment.getId()));

        MentoringAssignment assignment = ensureMentoringAssignment(
                skillMembership.getId(),
                flow.teamId(),
                flow.loadType().getId(),
                version.getId(),
                flow.period(),
                flow.level(),
                flow.planYear(),
                new BigDecimal(flow.hoursPerWeek()),
                "Назначение курса «" + flow.templateName() + "»."
        );
        ensureMentoringAssignmentEnrollment(assignment.getId(), flow.employeeMembership().getId());
        for (Article article : articles) {
            ensureArticleAssignment(assignment.getId(), article.getId());
        }
    }

    private void addOptions(Question question, List<SeedOption> options) {
        for (int index = 0; index < options.size(); index++) {
            ensureQuestionOption(question.getId(), index + 1, options.get(index).text(), options.get(index).correct());
        }
    }

    private static String normalizedBody(String body) {
        return body == null ? null : body.replace("\r\n", "\n").strip();
    }

    private static String readSeedArticle(String key) {
        try {
            return StreamUtils.copyToString(
                    new ClassPathResource("seed/articles/" + key + ".md").getInputStream(),
                    StandardCharsets.UTF_8
            ).replace("\r\n", "\n").strip();
        } catch (IOException failed) {
            throw new UncheckedIOException("Seed article is missing: " + key, failed);
        }
    }

    private record SeedArticle(String key, String title, String description) {
    }

    private record SeedOption(String text, boolean correct) {
    }

    private record SeedFlow(Skill skill,
                            SkillMembership skillMembership,
                            TeamMembership employeeMembership,
                            Integer teamId,
                            MentoringLoadType loadType,
                            String templateName,
                            String versionTitle,
                            String versionDescription,
                            List<SeedArticle> articles,
                            String topicName,
                            String assessmentTitle,
                            String assessmentDescription,
                            String singleQuestion,
                            List<SeedOption> singleOptions,
                            String multipleQuestion,
                            List<SeedOption> multipleOptions,
                            List<QuestionTypeSupport.MatchingPair> matchingPairs,
                            String textQuestion,
                            String textAnswer,
                            int level,
                            int period,
                            int planYear,
                            String hoursPerWeek) {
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
                "Тип нагрузки, разрешённый наставнику по навыку."
        );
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
                                  String contentFolderKey,
                                  String body) {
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
                    true,
                    body
            );
        }

        if (!Objects.equals(existing.getSkillId(), skillId)
                || !Objects.equals(existing.getSkillMembershipId(), skillMembershipId)
                || !Objects.equals(existing.getCourseVersionId(), courseVersionId)
                || existing.getOrdinal() != ordinal
                || !title.equals(existing.getTitle())
                || !Objects.equals(description, existing.getDescription())
                || !Objects.equals(body, normalizedBody(existing.getBody()))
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
                    true,
                    body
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
