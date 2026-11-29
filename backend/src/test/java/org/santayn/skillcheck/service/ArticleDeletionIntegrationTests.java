package org.santayn.skillcheck.service;

import org.junit.jupiter.api.Test;
import org.santayn.skillcheck.models.ai.AiJob;
import org.santayn.skillcheck.models.ai.AiJobStatus;
import org.santayn.skillcheck.models.ai.AiJobType;
import org.santayn.skillcheck.models.article.Article;
import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.santayn.skillcheck.models.article.ArticleAssessmentLink;
import org.santayn.skillcheck.models.person.Person;
import org.santayn.skillcheck.models.question.Question;
import org.santayn.skillcheck.models.question.QuestionTypeSupport;
import org.santayn.skillcheck.models.skill.Skill;
import org.santayn.skillcheck.models.assessment.AssessmentAssignment;
import org.santayn.skillcheck.models.assessment.AssessmentAttempt;
import org.santayn.skillcheck.models.topic.Topic;
import org.santayn.skillcheck.repository.AiJobRepository;
import org.santayn.skillcheck.repository.ArticleMaterialRepository;
import org.santayn.skillcheck.repository.ArticleRepository;
import org.santayn.skillcheck.repository.ArticleAssessmentLinkRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.QuestionRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.santayn.skillcheck.repository.AssessmentAssignmentRepository;
import org.santayn.skillcheck.repository.AssessmentAttemptRepository;
import org.santayn.skillcheck.repository.AssessmentRepository;
import org.santayn.skillcheck.repository.TopicRepository;
import org.santayn.skillcheck.service.ai.AiJobService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:skill_check_article_delete;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS CITEXT AS VARCHAR"
})
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ArticleDeletionIntegrationTests {

    @Autowired private ArticleService articleService;
    @Autowired private ArticleMaterialService articleMaterialService;
    @Autowired private ArticleAssessmentLinkService articleAssessmentLinkService;
    @Autowired private AiJobService aiJobService;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private ArticleRepository articleRepository;
    @Autowired private ArticleMaterialRepository articleMaterialRepository;
    @Autowired private ArticleAssessmentLinkRepository articleAssessmentLinkRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private TopicRepository topicRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private AssessmentRepository assessmentRepository;
    @Autowired private AssessmentAssignmentRepository assessmentAssignmentRepository;
    @Autowired private AssessmentAttemptRepository assessmentAttemptRepository;
    @Autowired private PersonRepository personRepository;
    @Autowired private AiJobRepository aiJobRepository;

    @Value("${app.storage.article-materials-dir}")
    private String materialsDir;

    @Test
    void deletesArticleWithMaterialsFilesTopicsAssessmentLinksAndDetachesAiJobs() {
        Article article = article();
        ArticleMaterial material = generatedMaterial(article.getId());
        Path file = materialFile(material);
        assertThat(file).exists();
        Topic topic = topic(article);
        org.santayn.skillcheck.models.assessment.Assessment assessment = test();
        linkAssessment(article.getId(), assessment.getId());
        AssessmentAssignment articleAssignment = assessmentAssignmentRepository
                .findFirstByAssessmentIdAndCourseArticleId(assessment.getId(), article.getId())
                .orElseThrow();
        AiJob queued = aiJobService.enqueue(AiJobType.PRESENTATION_OUTLINE, null, article.getId().longValue(), Map.of());
        AiJob unrelated = aiJobService.enqueue(AiJobType.TEXT_GRADING, null, article.getId().longValue(), Map.of());

        articleService.delete(article.getId());

        assertThat(articleRepository.existsById(article.getId())).isFalse();
        assertThat(articleMaterialRepository.existsById(material.getId())).isFalse();
        assertThat(file).doesNotExist();
        assertThat(topicRepository.existsById(topic.getId())).isFalse();
        assertThat(articleAssessmentLinkRepository.findByCourseArticleIdOrderByIdAsc(article.getId())).isEmpty();
        assertThat(assessmentAssignmentRepository.existsById(articleAssignment.getId())).isFalse();
        assertThat(assessmentRepository.existsById(assessment.getId())).isTrue();

        AiJob failed = aiJobRepository.findById(queued.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(AiJobStatus.FAILED);
        assertThat(failed.getTargetId()).isNull();
        assertThat(failed.getError()).isEqualTo("Статья удалена.");
        // targetId задачи проверки ответа — id ответа сотрудника, а не статьи.
        AiJob untouched = aiJobRepository.findById(unrelated.getId()).orElseThrow();
        assertThat(untouched.getStatus()).isEqualTo(AiJobStatus.QUEUED);
        assertThat(untouched.getTargetId()).isEqualTo(article.getId().longValue());
    }

    @Test
    void blocksDeletionWhenTopicHasQuestionsAndKeepsMaterials() {
        Article article = article();
        ArticleMaterial material = generatedMaterial(article.getId());
        Topic topic = topic(article);
        Question question = new Question();
        question.setTopicId(topic.getId());
        question.setCourseArticleId(article.getId());
        question.setType(QuestionTypeSupport.TYPE_TEXT);
        question.setQuestion("Вопрос");
        question.setCorrectAnswer("ответ");
        questionRepository.saveAndFlush(question);

        assertThatThrownBy(() -> articleService.delete(article.getId()))
                .isInstanceOf(AuthConflictException.class)
                .hasMessageStartingWith("Нельзя удалить статью:")
                .hasMessageContaining("вопросы (1)");

        assertThat(articleRepository.existsById(article.getId())).isTrue();
        assertThat(articleMaterialRepository.existsById(material.getId())).isTrue();
        assertThat(materialFile(material)).exists();
        assertThat(topicRepository.existsById(topic.getId())).isTrue();
    }

    @Test
    void blocksDeletionWhenEmployeesAttemptedArticleAssessment() {
        Article article = article();
        org.santayn.skillcheck.models.assessment.Assessment assessment = test();
        linkAssessment(article.getId(), assessment.getId());
        AssessmentAssignment assignment = assessmentAssignmentRepository
                .findFirstByAssessmentIdAndCourseArticleId(assessment.getId(), article.getId())
                .orElseThrow();
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setAssessmentAssignmentId(assignment.getId());
        attempt.setPersonId(person().getId());
        assessmentAttemptRepository.saveAndFlush(attempt);

        assertThatThrownBy(() -> articleService.delete(article.getId()))
                .isInstanceOf(AuthConflictException.class)
                .hasMessageContaining("попыток: 1");

        assertThat(articleRepository.existsById(article.getId())).isTrue();
        assertThat(assessmentAssignmentRepository.existsById(assignment.getId())).isTrue();
    }

    @Test
    void keepsMaterialFilesWhenTransactionRollsBack() {
        Article article = article();
        ArticleMaterial material = generatedMaterial(article.getId());

        transactionTemplate.executeWithoutResult(status -> {
            articleMaterialService.deleteAllForArticle(article.getId());
            status.setRollbackOnly();
        });

        assertThat(articleMaterialRepository.existsById(material.getId())).isTrue();
        assertThat(materialFile(material)).exists();
    }

    @Test
    void deletesArticleWhoseMaterialFileIsAlreadyMissing() throws Exception {
        Article article = article();
        ArticleMaterial material = generatedMaterial(article.getId());
        Files.delete(materialFile(material));

        articleService.delete(article.getId());

        assertThat(articleRepository.existsById(article.getId())).isFalse();
        assertThat(articleMaterialRepository.existsById(material.getId())).isFalse();
    }

    private Article article() {
        Skill skill = new Skill();
        skill.setName("Навык " + System.nanoTime());
        skill = skillRepository.saveAndFlush(skill);
        Article article = new Article();
        article.setSkillId(skill.getId());
        article.setTitle("Статья");
        article.setContentFolderKey("delete-assessment-" + System.nanoTime());
        return articleRepository.saveAndFlush(article);
    }

    private ArticleMaterial generatedMaterial(Integer articleId) {
        return articleMaterialService.saveGenerated(
                articleId, "slides.pptx", "application/octet-stream", "content".getBytes(StandardCharsets.UTF_8)
        );
    }

    private Path materialFile(ArticleMaterial material) {
        return Path.of(materialsDir).toAbsolutePath().normalize().resolve(material.getStoredPath()).normalize();
    }

    private Topic topic(Article article) {
        Topic topic = new Topic();
        topic.setSkillId(article.getSkillId());
        topic.setCourseArticleId(article.getId());
        topic.setName("Тема");
        return topicRepository.saveAndFlush(topic);
    }

    private org.santayn.skillcheck.models.assessment.Assessment test() {
        org.santayn.skillcheck.models.assessment.Assessment assessment = new org.santayn.skillcheck.models.assessment.Assessment();
        assessment.setTitle("Ассессмент статьи");
        assessment.setAttemptsAllowed(1);
        assessment.setQuestionCount(1);
        return assessmentRepository.saveAndFlush(assessment);
    }

    /** Как при привязке ассессмента в интерфейсе: связь и автоматическое назначение со scope «статья». */
    private void linkAssessment(Integer articleId, Integer assessmentId) {
        ArticleAssessmentLink link = new ArticleAssessmentLink();
        link.setCourseArticleId(articleId);
        link.setAssessmentId(assessmentId);
        articleAssessmentLinkRepository.saveAndFlush(link);
        articleAssessmentLinkService.ensureArticleAssessmentAvailability(articleId, assessmentId);
        assertThat(articleAssessmentLinkService.findAssessmentIdsByArticleId(articleId)).containsExactly(assessmentId);
    }

    private Person person() {
        Person person = new Person();
        person.setFirstName("Сотрудник");
        person.setLastName("Тестовый");
        person.setDateOfBirth(LocalDate.of(2000, 1, 1));
        person.setEmail("article-delete-" + System.nanoTime() + "@assessment.local");
        person.setPhone("");
        return personRepository.saveAndFlush(person);
    }
}
