package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.team.TeamMembership;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleAssignment;
import org.santayn.skillcheck.models.article.EmployeeArticleProgress;
import org.santayn.skillcheck.models.team.Team;
import org.santayn.skillcheck.models.skill.SkillMembership;
import org.santayn.skillcheck.models.skill.SkillMembershipLoadType;
import org.santayn.skillcheck.models.mentor.MentoringAssignment;
import org.santayn.skillcheck.models.mentor.MentoringAssignmentEnrollment;
import org.santayn.skillcheck.models.mentor.MentoringLoadType;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.DepartmentSkillRepository;
import org.santayn.skillcheck.repository.TeamMembershipRepository;
import org.santayn.skillcheck.repository.TeamRepository;
import org.santayn.skillcheck.repository.ArticleAssignmentRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.EmployeeArticleProgressRepository;
import org.santayn.skillcheck.repository.SkillMembershipLoadTypeRepository;
import org.santayn.skillcheck.repository.SkillMembershipRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentEnrollmentRepository;
import org.santayn.skillcheck.repository.MentoringAssignmentRepository;
import org.santayn.skillcheck.repository.MentoringLoadTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MentoringService {

    private final MentoringLoadTypeRepository mentoringLoadTypeRepository;
    private final SkillMembershipLoadTypeRepository skillMembershipLoadTypeRepository;
    private final SkillMembershipRepository skillMembershipRepository;
    private final MentoringAssignmentRepository mentoringAssignmentRepository;
    private final MentoringAssignmentEnrollmentRepository mentoringAssignmentEnrollmentRepository;
    private final DepartmentSkillRepository departmentSkillRepository;
    private final TeamRepository teamRepository;
    private final TeamMembershipRepository teamMembershipRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final ArticleRepository articleRepository;
    private final ArticleAssignmentRepository articleAssignmentRepository;
    private final EmployeeArticleProgressRepository employeeArticleProgressRepository;
    private final PersonRepository personRepository;

    @Transactional(readOnly = true)
    public List<MentoringLoadType> findLoadTypes() {
        return mentoringLoadTypeRepository.findAll();
    }

    @Transactional(readOnly = true)
    public MentoringLoadType getLoadType(Integer id) {
        return mentoringLoadTypeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Mentoring load type not found: " + id));
    }

    @Transactional
    public MentoringLoadType createLoadType(String name, String description) {
        String normalizedName = DepartmentService.requireText(name, "Name");
        mentoringLoadTypeRepository.findByName(normalizedName).ifPresent(existing -> {
            throw new AuthConflictException("Mentoring load type already exists: " + normalizedName);
        });

        MentoringLoadType loadType = new MentoringLoadType();
        loadType.setName(normalizedName);
        loadType.setDescription(DepartmentService.trimToNull(description));
        return mentoringLoadTypeRepository.save(loadType);
    }

    @Transactional
    public MentoringLoadType updateLoadType(Integer id, String name, String description) {
        MentoringLoadType loadType = getLoadType(id);
        String normalizedName = DepartmentService.requireText(name, "Name");
        if (!normalizedName.equals(loadType.getName()) && mentoringLoadTypeRepository.existsByNameAndIdNot(normalizedName, id)) {
            throw new AuthConflictException("Mentoring load type already exists: " + normalizedName);
        }

        loadType.setName(normalizedName);
        loadType.setDescription(DepartmentService.trimToNull(description));
        return loadType;
    }

    @Transactional(readOnly = true)
    public List<SkillMembershipLoadType> findSkillLoadTypes(Integer skillMembershipId, Integer mentoringLoadTypeId) {
        if (skillMembershipId != null && mentoringLoadTypeId != null) {
            return skillMembershipLoadTypeRepository
                    .findBySkillMembershipIdAndMentoringLoadTypeIdAndRemovedAtUtcIsNull(skillMembershipId, mentoringLoadTypeId)
                    .map(List::of)
                    .orElseGet(List::of);
        }
        if (skillMembershipId != null) {
            return skillMembershipLoadTypeRepository.findBySkillMembershipIdAndRemovedAtUtcIsNull(skillMembershipId);
        }
        if (mentoringLoadTypeId != null) {
            return skillMembershipLoadTypeRepository.findByMentoringLoadTypeIdAndRemovedAtUtcIsNull(mentoringLoadTypeId);
        }
        return skillMembershipLoadTypeRepository.findAll();
    }

    @Transactional
    public SkillMembershipLoadType addSkillLoadType(Integer skillMembershipId,
                                                        Integer mentoringLoadTypeId,
                                                        String notes) {
        requireSkillMembership(skillMembershipId);
        requireLoadType(mentoringLoadTypeId);

        return skillMembershipLoadTypeRepository
                .findBySkillMembershipIdAndMentoringLoadTypeIdAndRemovedAtUtcIsNull(skillMembershipId, mentoringLoadTypeId)
                .orElseGet(() -> {
                    SkillMembershipLoadType skillLoadType = new SkillMembershipLoadType();
                    skillLoadType.setSkillMembershipId(skillMembershipId);
                    skillLoadType.setMentoringLoadTypeId(mentoringLoadTypeId);
                    skillLoadType.setStatus(1);
                    skillLoadType.setAssignedAtUtc(Instant.now());
                    skillLoadType.setNotes(DepartmentService.trimToNull(notes));
                    return skillMembershipLoadTypeRepository.save(skillLoadType);
                });
    }

    @Transactional
    public SkillMembershipLoadType updateSkillLoadTypeStatus(Integer skillLoadTypeId, int status) {
        SkillMembershipLoadType skillLoadType = skillMembershipLoadTypeRepository.findById(skillLoadTypeId)
                .orElseThrow(() -> new IllegalArgumentException("Skill membership load type not found: " + skillLoadTypeId));
        int normalizedStatus = normalizeStatus(status, 1, 3, 1);
        skillLoadType.setStatus(normalizedStatus);
        skillLoadType.setRemovedAtUtc(normalizedStatus == 3 ? Instant.now() : null);
        return skillLoadType;
    }

    @Transactional
    public SkillMembershipLoadType updateSkillLoadType(Integer skillLoadTypeId, int status, String notes) {
        SkillMembershipLoadType skillLoadType = skillMembershipLoadTypeRepository.findById(skillLoadTypeId)
                .orElseThrow(() -> new IllegalArgumentException("Skill membership load type not found: " + skillLoadTypeId));
        int normalizedStatus = normalizeStatus(status, 1, 3, 1);
        skillLoadType.setStatus(normalizedStatus);
        skillLoadType.setRemovedAtUtc(normalizedStatus == 3 ? Instant.now() : null);
        skillLoadType.setNotes(DepartmentService.trimToNull(notes));
        return skillLoadType;
    }

    @Transactional(readOnly = true)
    public List<MentoringAssignment> findAssignments(Integer teamId,
                                                    Integer skillMembershipId,
                                                    Integer courseVersionId,
                                                    Integer departmentId,
                                                    Integer loadTypeId,
                                                    Integer level,
                                                    Integer period,
                                                    Integer planYear,
                                                    Integer status) {
        return mentoringAssignmentRepository.findByFilters(
                teamId,
                skillMembershipId,
                courseVersionId,
                departmentId,
                loadTypeId,
                level,
                period,
                planYear,
                status
        );
    }

    @Transactional(readOnly = true)
    public MentoringAssignment getAssignment(Integer id) {
        return mentoringAssignmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Mentoring assignment not found: " + id));
    }

    @Transactional
    public MentoringAssignment createAssignment(Integer skillMembershipId,
                                               Integer teamId,
                                               Integer loadTypeId,
                                               Integer courseVersionId,
                                               int period,
                                               Integer level,
                                               int planYear,
                                               BigDecimal hoursPerWeek,
                                               Integer status,
                                               String notes) {
        SkillMembership skillMembership = requireSkillMembership(skillMembershipId);
        Team team = requireTeam(teamId);
        requireLoadType(loadTypeId);
        requireSkillAssignedToDepartment(team.getDepartmentId(), skillMembership.getSkillId());
        requireCourseVersionMatchesSkill(courseVersionId, skillMembership.getSkillId());
        requireSkillLoadType(skillMembershipId, loadTypeId);
        requirePeriod(period);
        requireLevel(level);
        requirePlanYear(planYear);
        if (mentoringAssignmentRepository.existsBySkillIdAndTeamIdAndLevelAndPlanYearAndPeriod(
                skillMembership.getSkillId(),
                teamId,
                level,
                planYear,
                period
        )) {
            throw new AuthConflictException("Mentoring assignment already exists for this skill, team and term.");
        }

        MentoringAssignment assignment = new MentoringAssignment();
        assignment.setSkillMembershipId(skillMembershipId);
        assignment.setTeamId(teamId);
        assignment.setLoadTypeId(loadTypeId);
        assignment.setCourseVersionId(courseVersionId);
        assignment.setPeriod(period);
        assignment.setLevel(level);
        assignment.setPlanYear(planYear);
        assignment.setHoursPerWeek(requireNonNegative(hoursPerWeek, "HoursPerWeek"));
        assignment.setStatus(normalizeStatus(status, 1, 4, 1));
        assignment.setNotes(DepartmentService.trimToNull(notes));
        return mentoringAssignmentRepository.save(assignment);
    }

    @Transactional
    public MentoringAssignment updateAssignment(Integer mentoringAssignmentId,
                                               Integer skillMembershipId,
                                               Integer teamId,
                                               Integer loadTypeId,
                                               Integer courseVersionId,
                                               int period,
                                               Integer level,
                                               int planYear,
                                               BigDecimal hoursPerWeek,
                                               Integer status,
                                               String notes) {
        MentoringAssignment assignment = getAssignment(mentoringAssignmentId);
        SkillMembership skillMembership = requireSkillMembership(skillMembershipId);
        Team team = requireTeam(teamId);
        requireLoadType(loadTypeId);
        requireSkillAssignedToDepartment(team.getDepartmentId(), skillMembership.getSkillId());
        requireCourseVersionMatchesSkill(courseVersionId, skillMembership.getSkillId());
        requireSkillLoadType(skillMembershipId, loadTypeId);
        requirePeriod(period);
        requireLevel(level);
        requirePlanYear(planYear);
        if (mentoringAssignmentRepository.existsBySkillIdAndTeamIdAndLevelAndPlanYearAndPeriodAndIdNot(
                skillMembership.getSkillId(),
                teamId,
                level,
                planYear,
                period,
                mentoringAssignmentId
        )) {
            throw new AuthConflictException("Mentoring assignment already exists for this skill, team and term.");
        }

        assignment.setSkillMembershipId(skillMembershipId);
        assignment.setTeamId(teamId);
        assignment.setLoadTypeId(loadTypeId);
        assignment.setCourseVersionId(courseVersionId);
        assignment.setPeriod(period);
        assignment.setLevel(level);
        assignment.setPlanYear(planYear);
        assignment.setHoursPerWeek(requireNonNegative(hoursPerWeek, "HoursPerWeek"));
        assignment.setStatus(normalizeStatus(status, 1, 4, assignment.getStatus()));
        assignment.setNotes(DepartmentService.trimToNull(notes));
        return assignment;
    }

    @Transactional
    public MentoringAssignment updateAssignmentStatus(Integer mentoringAssignmentId, int status) {
        MentoringAssignment assignment = getAssignment(mentoringAssignmentId);
        assignment.setStatus(normalizeStatus(status, 1, 4, 1));
        return assignment;
    }

    @Transactional(readOnly = true)
    public List<MentoringAssignmentEnrollment> findEnrollments(Integer mentoringAssignmentId,
                                                              Integer teamMembershipId,
                                                              Integer teamId,
                                                              Integer status) {
        return mentoringAssignmentEnrollmentRepository.findByFilters(mentoringAssignmentId, teamMembershipId, teamId, status);
    }

    @Transactional
    public MentoringAssignmentEnrollment enroll(Integer mentoringAssignmentId, Integer teamMembershipId, Integer status) {
        MentoringAssignment assignment = getAssignment(mentoringAssignmentId);
        TeamMembership teamMembership = teamMembershipRepository.findById(teamMembershipId)
                .orElseThrow(() -> new IllegalArgumentException("Team membership not found: " + teamMembershipId));
        if (!assignment.getTeamId().equals(teamMembership.getTeamId())) {
            throw new IllegalArgumentException("Team membership does not belong to assignment team.");
        }

        return mentoringAssignmentEnrollmentRepository
                .findByFilters(mentoringAssignmentId, teamMembershipId, assignment.getTeamId(), null)
                .stream()
                .filter(existing -> existing.getRemovedAtUtc() == null && (existing.getStatus() == 1 || existing.getStatus() == 2))
                .findFirst()
                .orElseGet(() -> {
                    MentoringAssignmentEnrollment enrollment = new MentoringAssignmentEnrollment();
                    int normalizedStatus = normalizeStatus(status, 1, 4, 1);
                    enrollment.setMentoringAssignmentId(mentoringAssignmentId);
                    enrollment.setTeamMembershipId(teamMembershipId);
                    enrollment.setTeamId(teamMembership.getTeamId());
                    enrollment.setStatus(normalizedStatus);
                    enrollment.setEnrolledAtUtc(Instant.now());
                    if (normalizedStatus == 3 || normalizedStatus == 4) {
                        enrollment.setRemovedAtUtc(Instant.now());
                    }
                    return mentoringAssignmentEnrollmentRepository.save(enrollment);
                });
    }

    @Transactional
    public MentoringAssignmentEnrollment updateEnrollmentStatus(Integer enrollmentId, int status) {
        MentoringAssignmentEnrollment enrollment = mentoringAssignmentEnrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new IllegalArgumentException("Mentoring assignment enrollment not found: " + enrollmentId));
        int normalizedStatus = normalizeStatus(status, 1, 4, 1);
        enrollment.setStatus(normalizedStatus);
        enrollment.setRemovedAtUtc(normalizedStatus == 3 || normalizedStatus == 4 ? Instant.now() : null);
        return enrollment;
    }

    @Transactional(readOnly = true)
    public List<ArticleAssignment> findArticleAssignments(Integer mentoringAssignmentId, Integer courseArticleId) {
        if (mentoringAssignmentId != null && courseArticleId != null) {
            return articleAssignmentRepository
                    .findByMentoringAssignmentIdAndCourseArticleId(mentoringAssignmentId, courseArticleId)
                    .map(List::of)
                    .orElseGet(List::of);
        }
        if (mentoringAssignmentId != null) {
            return articleAssignmentRepository.findByMentoringAssignmentId(mentoringAssignmentId);
        }
        if (courseArticleId != null) {
            return articleAssignmentRepository.findByCourseArticleId(courseArticleId);
        }
        return articleAssignmentRepository.findAll();
    }

    @Transactional
    public ArticleAssignment assignArticle(Integer mentoringAssignmentId,
                                           Integer courseArticleId,
                                           Instant availableFromUtc,
                                           Instant dueToUtc,
                                           Instant closedAtUtc,
                                           boolean required,
                                           int minProgressPercent,
                                           Integer status) {
        MentoringAssignment assignment = getAssignment(mentoringAssignmentId);
        SkillMembership skillMembership = requireSkillMembership(assignment.getSkillMembershipId());
        Article article = articleRepository.findById(courseArticleId)
                .orElseThrow(() -> new IllegalArgumentException("Course article not found: " + courseArticleId));
        requireArticleMatchesAssignment(assignment, skillMembership, article);
        requireTimeRange(availableFromUtc, dueToUtc, closedAtUtc);
        requirePercent(minProgressPercent, "MinProgressPercent");

        return articleAssignmentRepository
                .findByMentoringAssignmentIdAndCourseArticleId(mentoringAssignmentId, courseArticleId)
                .orElseGet(() -> {
                    ArticleAssignment articleAssignment = new ArticleAssignment();
                    articleAssignment.setMentoringAssignmentId(mentoringAssignmentId);
                    articleAssignment.setCourseArticleId(courseArticleId);
                    articleAssignment.setAvailableFromUtc(availableFromUtc);
                    articleAssignment.setDueToUtc(dueToUtc);
                    articleAssignment.setClosedAtUtc(closedAtUtc);
                    articleAssignment.setRequired(required);
                    articleAssignment.setMinProgressPercent(minProgressPercent);
                    articleAssignment.setStatus(normalizeStatus(status, 1, 4, 1));
                    articleAssignment.setCreatedAtUtc(Instant.now());
                    articleAssignment.setSnapshotCourseVersionId(
                            article.getCourseVersionId() != null ? article.getCourseVersionId() : assignment.getCourseVersionId()
                    );
                    articleAssignment.setSnapshotTeamId(assignment.getTeamId());
                    articleAssignment.setSnapshotMentorPersonId(skillMembership.getPersonId());
                    articleAssignment.setSnapshotPeriod(assignment.getPeriod());
                    articleAssignment.setSnapshotPlanYear(assignment.getPlanYear());
                    return articleAssignmentRepository.save(articleAssignment);
                });
    }

    @Transactional
    public ArticleAssignment updateArticleAssignmentStatus(Integer articleAssignmentId, int status) {
        ArticleAssignment articleAssignment = articleAssignmentRepository.findById(articleAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Article assignment not found: " + articleAssignmentId));
        int normalizedStatus = normalizeStatus(status, 1, 4, 1);
        articleAssignment.setStatus(normalizedStatus);
        if (normalizedStatus == 3 && articleAssignment.getClosedAtUtc() == null) {
            articleAssignment.setClosedAtUtc(Instant.now());
        }
        return articleAssignment;
    }

    @Transactional
    public ArticleAssignment updateArticleAssignment(Integer articleAssignmentId,
                                                     Integer courseArticleId,
                                                     Instant availableFromUtc,
                                                     Instant dueToUtc,
                                                     Instant closedAtUtc,
                                                     boolean required,
                                                     int minProgressPercent,
                                                     Integer status) {
        ArticleAssignment articleAssignment = articleAssignmentRepository.findById(articleAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Article assignment not found: " + articleAssignmentId));
        MentoringAssignment assignment = getAssignment(articleAssignment.getMentoringAssignmentId());
        SkillMembership skillMembership = requireSkillMembership(assignment.getSkillMembershipId());
        Article article = articleRepository.findById(courseArticleId)
                .orElseThrow(() -> new IllegalArgumentException("Course article not found: " + courseArticleId));
        requireArticleMatchesAssignment(assignment, skillMembership, article);
        articleAssignmentRepository
                .findByMentoringAssignmentIdAndCourseArticleId(articleAssignment.getMentoringAssignmentId(), courseArticleId)
                .filter(existing -> !existing.getId().equals(articleAssignmentId))
                .ifPresent(existing -> {
                    throw new AuthConflictException("Article assignment already exists for this article and mentoring assignment.");
                });
        requireTimeRange(availableFromUtc, dueToUtc, closedAtUtc);
        requirePercent(minProgressPercent, "MinProgressPercent");

        articleAssignment.setCourseArticleId(courseArticleId);
        articleAssignment.setAvailableFromUtc(availableFromUtc);
        articleAssignment.setDueToUtc(dueToUtc);
        articleAssignment.setClosedAtUtc(closedAtUtc);
        articleAssignment.setRequired(required);
        articleAssignment.setMinProgressPercent(minProgressPercent);
        articleAssignment.setStatus(normalizeStatus(status, 1, 4, articleAssignment.getStatus()));
        articleAssignment.setSnapshotCourseVersionId(
                article.getCourseVersionId() != null ? article.getCourseVersionId() : assignment.getCourseVersionId()
        );
        articleAssignment.setSnapshotTeamId(assignment.getTeamId());
        articleAssignment.setSnapshotMentorPersonId(skillMembership.getPersonId());
        articleAssignment.setSnapshotPeriod(assignment.getPeriod());
        articleAssignment.setSnapshotPlanYear(assignment.getPlanYear());
        return articleAssignment;
    }

    @Transactional(readOnly = true)
    public List<EmployeeArticleProgress> findProgress(Integer articleAssignmentId, Integer mentoringAssignmentEnrollmentId) {
        if (articleAssignmentId != null && mentoringAssignmentEnrollmentId != null) {
            return employeeArticleProgressRepository
                    .findByArticleAssignmentIdAndMentoringAssignmentEnrollmentId(articleAssignmentId, mentoringAssignmentEnrollmentId)
                    .map(List::of)
                    .orElseGet(List::of);
        }
        if (articleAssignmentId != null) {
            return employeeArticleProgressRepository.findByArticleAssignmentId(articleAssignmentId);
        }
        if (mentoringAssignmentEnrollmentId != null) {
            return employeeArticleProgressRepository.findByMentoringAssignmentEnrollmentId(mentoringAssignmentEnrollmentId);
        }
        return employeeArticleProgressRepository.findAll();
    }

    @Transactional
    public EmployeeArticleProgress updateProgress(Integer articleAssignmentId,
                                                 Integer mentoringAssignmentEnrollmentId,
                                                 int progressPercent,
                                                 Integer status,
                                                 Integer completionSource,
                                                 Integer completedByPersonId,
                                                 Long lastPositionSeconds,
                                                 Long timeSpentSeconds) {
        ArticleAssignment articleAssignment = articleAssignmentRepository.findById(articleAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Article assignment not found: " + articleAssignmentId));
        MentoringAssignmentEnrollment enrollment = mentoringAssignmentEnrollmentRepository.findById(mentoringAssignmentEnrollmentId)
                .orElseThrow(() -> new IllegalArgumentException("Mentoring assignment enrollment not found: " + mentoringAssignmentEnrollmentId));
        if (!articleAssignment.getMentoringAssignmentId().equals(enrollment.getMentoringAssignmentId())) {
            throw new IllegalArgumentException("Enrollment does not belong to article assignment mentoring assignment.");
        }
        requirePercent(progressPercent, "ProgressPercent");
        if (completedByPersonId != null && !personRepository.existsById(completedByPersonId)) {
            throw new IllegalArgumentException("Person not found: " + completedByPersonId);
        }
        requireNonNegative(lastPositionSeconds, "LastPositionSeconds");
        requireNonNegative(timeSpentSeconds, "TimeSpentSeconds");

        Instant now = Instant.now();
        EmployeeArticleProgress progress = employeeArticleProgressRepository
                .findByArticleAssignmentIdAndMentoringAssignmentEnrollmentId(articleAssignmentId, mentoringAssignmentEnrollmentId)
                .orElseGet(() -> {
                    EmployeeArticleProgress created = new EmployeeArticleProgress();
                    created.setArticleAssignmentId(articleAssignmentId);
                    created.setMentoringAssignmentEnrollmentId(mentoringAssignmentEnrollmentId);
                    created.setCreatedAtUtc(now);
                    return created;
                });

        int normalizedStatus = normalizeProgressStatus(status, progressPercent, articleAssignment.getMinProgressPercent());
        progress.setProgressPercent(progressPercent);
        progress.setStatus(normalizedStatus);
        if (progress.getFirstOpenedAtUtc() == null) {
            progress.setFirstOpenedAtUtc(now);
        }
        progress.setLastVisitedAtUtc(now);
        progress.setLastPositionSeconds(lastPositionSeconds);
        progress.setTimeSpentSeconds(timeSpentSeconds);
        if (normalizedStatus == 2) {
            if (progress.getCompletedAtUtc() == null) {
                progress.setCompletedAtUtc(now);
            }
            progress.setCompletionSource(completionSource == null ? 1 : completionSource);
            progress.setCompletedByPersonId(completedByPersonId);
        }
        progress.setUpdatedAtUtc(now);
        return employeeArticleProgressRepository.save(progress);
    }

    private SkillMembership requireSkillMembership(Integer skillMembershipId) {
        return skillMembershipRepository.findById(skillMembershipId)
                .orElseThrow(() -> new IllegalArgumentException("Skill membership not found: " + skillMembershipId));
    }

    private Team requireTeam(Integer teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new IllegalArgumentException("Team not found: " + teamId));
    }

    private void requireLoadType(Integer loadTypeId) {
        if (loadTypeId == null || !mentoringLoadTypeRepository.existsById(loadTypeId)) {
            throw new IllegalArgumentException("Mentoring load type not found: " + loadTypeId);
        }
    }

    private void requireSkillLoadType(Integer skillMembershipId, Integer loadTypeId) {
        skillMembershipLoadTypeRepository
                .findBySkillMembershipIdAndMentoringLoadTypeIdAndRemovedAtUtcIsNull(skillMembershipId, loadTypeId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Skill membership load type not found: " + skillMembershipId + "/" + loadTypeId
                ));
    }

    private void requireSkillAssignedToDepartment(Integer departmentId, Integer skillId) {
        if (!departmentSkillRepository.existsByDepartmentIdAndSkillId(departmentId, skillId)) {
            throw new IllegalArgumentException(
                    "Skill " + skillId + " is not assigned to department " + departmentId + "."
            );
        }
    }

    private void requireCourseVersionMatchesSkill(Integer courseVersionId, Integer skillId) {
        if (courseVersionId == null) {
            return;
        }
        Integer courseVersionSkillId = courseVersionRepository.findSkillIdByCourseVersionId(courseVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + courseVersionId));
        if (!courseVersionSkillId.equals(skillId)) {
            throw new IllegalArgumentException(
                    "Course version " + courseVersionId + " does not belong to skill " + skillId + "."
            );
        }
    }

    private void requireArticleMatchesAssignment(MentoringAssignment assignment,
                                                 SkillMembership skillMembership,
                                                 Article article) {
        Integer articleSkillId = article.getSkillId();
        if (articleSkillId == null) {
            if (article.getCourseVersionId() == null) {
                throw new IllegalArgumentException("Course article is not bound to a skill.");
            }
            requireCourseVersionMatchesSkill(article.getCourseVersionId(), skillMembership.getSkillId());
            articleSkillId = skillMembership.getSkillId();
        }
        if (!skillMembership.getSkillId().equals(articleSkillId)) {
            throw new IllegalArgumentException("Course article does not belong to assignment skill.");
        }
        if (article.getSkillMembershipId() != null
                && !article.getSkillMembershipId().equals(assignment.getSkillMembershipId())) {
            throw new IllegalArgumentException("Course article belongs to another mentor skill membership.");
        }
        if (assignment.getCourseVersionId() != null
                && article.getCourseVersionId() != null
                && !assignment.getCourseVersionId().equals(article.getCourseVersionId())) {
            throw new IllegalArgumentException("Course article does not belong to assignment course version.");
        }
    }

    private static void requirePeriod(int period) {
        if (period != 1 && period != 2) {
            throw new IllegalArgumentException("Period must be 1 or 2.");
        }
    }

    private static void requireLevel(Integer level) {
        if (level != null && level < 1) {
            throw new IllegalArgumentException("Level must be greater than or equal to 1.");
        }
    }

    private static void requirePlanYear(int planYear) {
        if (planYear < 2000) {
            throw new IllegalArgumentException("PlanYear must be greater than or equal to 2000.");
        }
    }

    private static void requirePercent(int value, String field) {
        if (value < 0 || value > 100) {
            throw new IllegalArgumentException(field + " must be between 0 and 100.");
        }
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String field) {
        BigDecimal actual = value == null ? BigDecimal.ZERO : value;
        if (actual.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(field + " must be non-negative.");
        }
        return actual;
    }

    private static void requireNonNegative(Long value, String field) {
        if (value != null && value < 0) {
            throw new IllegalArgumentException(field + " must be non-negative.");
        }
    }

    private static int normalizeStatus(Integer status, int min, int max, int defaultStatus) {
        int actual = status == null || status == 0 ? defaultStatus : status;
        if (actual < min || actual > max) {
            throw new IllegalArgumentException("Status must be between " + min + " and " + max + ".");
        }
        return actual;
    }

    private static int normalizeProgressStatus(Integer status, int progressPercent, int minProgressPercent) {
        if (status != null && status != 0) {
            return normalizeStatus(status, 1, 3, 1);
        }
        return progressPercent >= minProgressPercent ? 2 : 1;
    }

    private static void requireTimeRange(Instant availableFromUtc, Instant dueToUtc, Instant closedAtUtc) {
        if (availableFromUtc != null && dueToUtc != null && !availableFromUtc.isBefore(dueToUtc)) {
            throw new IllegalArgumentException("AvailableFromUtc must be before DueToUtc.");
        }
        if (dueToUtc != null && closedAtUtc != null && dueToUtc.isAfter(closedAtUtc)) {
            throw new IllegalArgumentException("DueToUtc must be before or equal to ClosedAtUtc.");
        }
        if (availableFromUtc != null && closedAtUtc != null && availableFromUtc.isAfter(closedAtUtc)) {
            throw new IllegalArgumentException("AvailableFromUtc must be before or equal to ClosedAtUtc.");
        }
    }
}
