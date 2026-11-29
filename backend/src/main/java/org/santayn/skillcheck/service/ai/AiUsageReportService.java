package org.santayn.skillcheck.service.ai;

import org.santayn.skillcheck.models.ai.AiEngine;
import org.santayn.skillcheck.models.ai.AiJob;
import org.santayn.skillcheck.models.ai.AiJobStatus;
import org.santayn.skillcheck.models.ai.AiJobType;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.QuestionResponse;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.repository.AiJobRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionResponseRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Отчёт о расходе ИИ для администраторов: всего, по типам задач, по наставникам и по корпоративным
 * командам. Проверка ответа относится к автору ассессмента и к командам сотрудника, остальные задачи — к тому,
 * кто их запустил.
 */
@Service
public class AiUsageReportService {

    private static final int TEAM_ROLE_EMPLOYEE = 1;
    private static final Map<String, String> TYPE_TITLES = Map.of(
            AiJobType.TEXT_GRADING, "Проверка ответов",
            AiJobType.CRITERIA_SUGGESTION, "Подсказка критериев",
            AiJobType.ARTICLE_SCAN, "Распознавание сканов",
            AiJobType.PRESENTATION_OUTLINE, "План презентации",
            AiJobType.PRESENTATION_BUILD, "Сборка презентации",
            AiJobType.IMAGE_GENERATION, "Генерация картинок"
    );

    private final AiProperties properties;
    private final AiJobRepository jobRepository;
    private final QuestionResponseRepository responseRepository;
    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentAssignmentRepository assignmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final PersonRepository personRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final TeamRepository teamRepository;

    public AiUsageReportService(AiProperties properties,
                                AiJobRepository jobRepository,
                                QuestionResponseRepository responseRepository,
                                AssessmentAttemptRepository attemptRepository,
                                AssessmentAssignmentRepository assignmentRepository,
                                AssessmentRepository assessmentRepository,
                                PersonRepository personRepository,
                                TeamMembershipRepository teamMembershipRepository,
                                TeamRepository teamRepository) {
        this.properties = properties;
        this.jobRepository = jobRepository;
        this.responseRepository = responseRepository;
        this.attemptRepository = attemptRepository;
        this.assignmentRepository = assignmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.personRepository = personRepository;
        this.teamMembershipRepository = teamMembershipRepository;
        this.teamRepository = teamRepository;
    }

    /** @param from первый день периода, @param to последний день (включительно); по умолчанию — текущий месяц */
    @Transactional(readOnly = true)
    public Report report(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
        LocalDate end = to != null ? to : LocalDate.now(ZoneOffset.UTC);
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("Конец периода раньше начала.");
        }
        Instant since = start.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant until = end.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<AiJob> jobs = jobRepository.findByCreatedAtUtcGreaterThanEqualAndCreatedAtUtcLessThan(since, until);

        Map<String, Row> byType = new LinkedHashMap<>();
        Map<String, Row> byEngine = new LinkedHashMap<>();
        Map<Integer, Row> byUser = new HashMap<>();
        Map<Integer, Row> byTeam = new HashMap<>();
        Row total = new Row();
        Attribution attribution = new Attribution();

        for (AiJob job : jobs) {
            total.add(job);
            byType.computeIfAbsent(job.getType(), key -> new Row()).add(job);
            String engine = AiEngine.LOCAL.equals(job.getEngine()) ? AiEngine.LOCAL : AiEngine.API;
            byEngine.computeIfAbsent(engine, key -> new Row()).add(job);
            if (AiJobType.TEXT_GRADING.equals(job.getType())) {
                GradingOwner owner = attribution.grading(job.getTargetId());
                byUser.computeIfAbsent(owner.mentorPersonId(), key -> new Row()).add(job);
                for (Integer teamId : owner.teamIds()) {
                    byTeam.computeIfAbsent(teamId, key -> new Row()).add(job);
                }
            } else {
                byUser.computeIfAbsent(job.getOwnerPersonId(), key -> new Row()).add(job);
            }
        }

        List<TypeUsage> types = byType.entrySet().stream()
                .map(entry -> new TypeUsage(entry.getKey(), TYPE_TITLES.getOrDefault(entry.getKey(), entry.getKey()), entry.getValue().usage()))
                .sorted(Comparator.comparingLong((TypeUsage usage) -> usage.usage().tokens()).reversed())
                .toList();
        List<UserUsage> users = byUser.entrySet().stream()
                .map(entry -> new UserUsage(entry.getKey(), attribution.personName(entry.getKey()), entry.getValue().usage()))
                .sorted(Comparator.comparingLong((UserUsage usage) -> usage.usage().tokens()).reversed())
                .toList();
        List<TeamUsage> teams = byTeam.entrySet().stream()
                .map(entry -> new TeamUsage(entry.getKey(), attribution.teamName(entry.getKey()), entry.getValue().usage()))
                .sorted(Comparator.comparingLong((TeamUsage usage) -> usage.usage().tokens()).reversed())
                .toList();

        List<EngineUsage> engines = byEngine.entrySet().stream()
                .map(entry -> new EngineUsage(entry.getKey(), AiEngine.title(entry.getKey()), entry.getValue().usage()))
                .toList();

        Instant monthStart = AiUsageService.startOfMonth();
        return new Report(
                start,
                end,
                properties.normalizedProvider(),
                total.usage(),
                properties.getMonthlyTokenLimit(),
                jobRepository.sumApiTokensSince(monthStart),
                types,
                users,
                teams,
                engines
        );
    }

    /** Кэш поиска автора ассессмента и команд сотрудника по ответу. */
    private final class Attribution {
        private final Map<Integer, String> people = new HashMap<>();
        private final Map<Integer, String> teams = new HashMap<>();
        private final Map<Integer, GradingOwner> byAttempt = new HashMap<>();

        GradingOwner grading(Long responseId) {
            Optional<QuestionResponse> response = responseId == null ? Optional.empty() : responseRepository.findById(responseId);
            if (response.isEmpty()) {
                return new GradingOwner(null, List.of());
            }
            return byAttempt.computeIfAbsent(response.get().getAssessmentAttemptId(), this::ownerOfAttempt);
        }

        private GradingOwner ownerOfAttempt(Integer attemptId) {
            AssessmentAttempt attempt = attemptRepository.findById(attemptId).orElse(null);
            if (attempt == null) {
                return new GradingOwner(null, List.of());
            }
            Integer mentor = assignmentRepository.findById(attempt.getAssessmentAssignmentId())
                    .flatMap(assignment -> assessmentRepository.findById(assignment.getAssessmentId()))
                    .map(assessment -> assessment.getAuthorPersonId())
                    .orElse(null);
            List<Integer> teamIds = teamMembershipRepository.findByPersonIdAndRemovedAtUtcIsNull(attempt.getPersonId())
                    .stream()
                    .filter(membership -> membership.getRole() == TEAM_ROLE_EMPLOYEE)
                    .map(TeamMembership::getTeamId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            return new GradingOwner(mentor, teamIds);
        }

        String personName(Integer personId) {
            if (personId == null) {
                return "Без автора (ассессменты администратора)";
            }
            return people.computeIfAbsent(personId, id -> personRepository.findById(id)
                    .map(Attribution::fullName)
                    .filter(name -> !name.isBlank())
                    .orElse("Пользователь удалён"));
        }

        String teamName(Integer teamId) {
            return teams.computeIfAbsent(teamId, id -> teamRepository.findById(id)
                    .map(team -> team.getName())
                    .orElse("Команда удалена"));
        }

        private static String fullName(Person person) {
            return Stream.of(person.getLastName(), person.getFirstName())
                    .filter(value -> value != null && !value.isBlank())
                    .collect(Collectors.joining(" "));
        }
    }

    private record GradingOwner(Integer mentorPersonId, List<Integer> teamIds) {
    }

    private static final class Row {
        private long jobs;
        private long failed;
        private long inputTokens;
        private long outputTokens;
        private long ocrPages;
        private long images;

        void add(AiJob job) {
            jobs++;
            if (job.getStatus() == AiJobStatus.FAILED) {
                failed++;
            }
            inputTokens += job.getInputTokens();
            outputTokens += job.getOutputTokens();
            ocrPages += job.getOcrPages();
            images += job.getImagesGenerated();
        }

        Usage usage() {
            return new Usage(jobs, failed, inputTokens, outputTokens, inputTokens + outputTokens, ocrPages, images);
        }
    }

    public record Usage(long jobs, long failed, long inputTokens, long outputTokens, long tokens, long ocrPages, long images) {
    }

    public record TypeUsage(String type, String title, Usage usage) {
    }

    public record UserUsage(Integer personId, String name, Usage usage) {
    }

    public record TeamUsage(Integer teamId, String name, Usage usage) {
    }

    /** api — внешний API (токены), local — собственные модели (без токенов). */
    public record EngineUsage(String engine, String title, Usage usage) {
    }

    public record Report(LocalDate from,
                         LocalDate to,
                         String provider,
                         Usage total,
                         long monthlyTokenLimit,
                         long monthTokens,
                         List<TypeUsage> byType,
                         List<UserUsage> byUser,
                         List<TeamUsage> byTeam,
                         List<EngineUsage> byEngine) {
    }

}
