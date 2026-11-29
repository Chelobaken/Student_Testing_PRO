package org.santayn.skillcheck.service;

import org.junit.jupiter.api.Test;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:skill_check_concurrency;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS CITEXT AS VARCHAR"
})
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AssessmentServiceConcurrencyIntegrationTests {

    @Autowired private AssessmentService assessmentService;
    @Autowired private PersonRepository personRepository;
    @Autowired private AssessmentRepository assessmentRepository;
    @Autowired private AssessmentAssignmentRepository assessmentAssignmentRepository;
    @Autowired private AssessmentAttemptRepository assessmentAttemptRepository;
    @Autowired private org.santayn.skillcheck.repository.QuestionRepository questionRepository;

    @Test
    void parallelStartCannotExceedAttemptLimit() throws Exception {
        Person person = new Person();
        person.setFirstName("Parallel");
        person.setLastName("Employee");
        person.setDateOfBirth(LocalDate.of(2000, 1, 1));
        person.setEmail("parallel-" + System.nanoTime() + "@assessment.local");
        person.setPhone("");
        person = personRepository.saveAndFlush(person);

        org.santayn.skillcheck.models.assessment.Assessment assessment = new org.santayn.skillcheck.models.assessment.Assessment();
        assessment.setTitle("Parallel start assessment");
        assessment.setAttemptsAllowed(1);
        assessment.setQuestionCount(1);
        assessment = assessmentRepository.saveAndFlush(assessment);

        AssessmentAssignment firstAssignment = activeAssignment(assessment.getId());
        AssessmentAssignment secondAssignment = activeAssignment(assessment.getId());

        Integer personId = person.getId();
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Object> first = executor.submit(() -> startAttempt(
                    startGate, firstAssignment.getId(), personId
            ));
            Future<Object> second = executor.submit(() -> startAttempt(
                    startGate, secondAssignment.getId(), personId
            ));
            startGate.countDown();

            List<Object> outcomes = List.of(
                    first.get(10, TimeUnit.SECONDS),
                    second.get(10, TimeUnit.SECONDS)
            );

            assertThat(outcomes).filteredOn(AssessmentAttempt.class::isInstance).hasSize(1);
            assertThat(outcomes).filteredOn(RuntimeException.class::isInstance).hasSize(1);
            assertThat(assessmentAttemptRepository.countByAssessmentIdAndPersonId(assessment.getId(), personId)).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void deletesAssessmentThatEmployeesAlreadyStarted() {
        Person person = new Person();
        person.setFirstName("Deleted");
        person.setLastName("Assessment");
        person.setDateOfBirth(LocalDate.of(2000, 1, 1));
        person.setEmail("deleted-" + System.nanoTime() + "@assessment.local");
        person.setPhone("");
        person = personRepository.saveAndFlush(person);

        org.santayn.skillcheck.models.assessment.Assessment assessment = new org.santayn.skillcheck.models.assessment.Assessment();
        assessment.setTitle("Assessment with attempts");
        assessment.setAttemptsAllowed(2);
        assessment.setQuestionCount(1);
        assessment = assessmentRepository.saveAndFlush(assessment);
        org.santayn.skillcheck.models.question.Question question = new org.santayn.skillcheck.models.question.Question();
        question.setAssessmentId(assessment.getId());
        question.setType(org.santayn.skillcheck.models.question.QuestionTypeSupport.TYPE_TEXT);
        question.setQuestion("Вопрос");
        question.setCorrectAnswer("ответ");
        question = questionRepository.saveAndFlush(question);
        AssessmentAssignment assignment = activeAssignment(assessment.getId());
        AssessmentAttempt attempt = assessmentService.startOrResumeAttemptWithRandomQuestions(assignment.getId(), person.getId(), null)
                .attempt();
        assessmentService.submitResponse(attempt.getId(), question.getId(), "ответ", List.of());

        assessmentService.delete(assessment.getId());

        assertThat(assessmentRepository.existsById(assessment.getId())).isFalse();
        assertThat(assessmentAssignmentRepository.findByAssessmentId(assessment.getId())).isEmpty();
    }

    private AssessmentAssignment activeAssignment(Integer assessmentId) {
        AssessmentAssignment assignment = new AssessmentAssignment();
        assignment.setAssessmentId(assessmentId);
        assignment.setScope(1);
        assignment.setAvailableFromUtc(Instant.now().minusSeconds(60));
        assignment.setAvailableUntilUtc(Instant.now().plusSeconds(3600));
        assignment.setStatus(2);
        return assessmentAssignmentRepository.saveAndFlush(assignment);
    }

    private Object startAttempt(CountDownLatch startGate, Integer assignmentId, Integer personId) {
        try {
            startGate.await(10, TimeUnit.SECONDS);
            return assessmentService.startAttempt(assignmentId, personId, null);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new IllegalStateException("Parallel start was interrupted", exception);
        } catch (RuntimeException exception) {
            return exception;
        }
    }
}
