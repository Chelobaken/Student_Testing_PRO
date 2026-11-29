package org.santayn.skillcheck.service;

import lombok.RequiredArgsConstructor;
import org.santayn.skillcheck.models.course.CourseTemplate;
import org.santayn.skillcheck.models.course.CourseVersion;
import org.santayn.skillcheck.repository.CourseTemplateRepository;
import org.santayn.skillcheck.repository.CourseVersionRepository;
import org.santayn.skillcheck.repository.PersonRepository;
import org.santayn.skillcheck.repository.SkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseTemplateRepository courseTemplateRepository;
    private final CourseVersionRepository courseVersionRepository;
    private final SkillRepository skillRepository;
    private final PersonRepository personRepository;

    @Transactional(readOnly = true)
    public List<CourseTemplate> findTemplates(Integer skillId, Integer authorPersonId, boolean publicOnly) {
        return courseTemplateRepository.findByFilters(skillId, authorPersonId, publicOnly);
    }

    @Transactional(readOnly = true)
    public CourseTemplate getTemplate(Integer id) {
        return courseTemplateRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Course template not found: " + id));
    }

    @Transactional
    public CourseTemplate createTemplate(Integer skillId, Integer authorPersonId, String name, boolean publicVisible) {
        if (!skillRepository.existsById(skillId)) {
            throw new IllegalArgumentException("Skill not found: " + skillId);
        }
        requirePerson(authorPersonId);

        String templateName = DepartmentService.requireText(name, "Name");
        if (courseTemplateRepository.existsBySkillIdAndName(skillId, templateName)) {
            throw new AuthConflictException("Course template already exists for skill: " + skillId + "/" + templateName);
        }

        CourseTemplate template = new CourseTemplate();
        template.setSkillId(skillId);
        template.setAuthorPersonId(authorPersonId);
        template.setName(templateName);
        template.setPublicVisible(publicVisible);
        template.setCreatedAt(Instant.now());
        return courseTemplateRepository.save(template);
    }

    @Transactional
    public CourseTemplate updateTemplate(Integer templateId,
                                         Integer skillId,
                                         Integer authorPersonId,
                                         String name,
                                         boolean publicVisible) {
        CourseTemplate template = getTemplate(templateId);
        if (!skillRepository.existsById(skillId)) {
            throw new IllegalArgumentException("Skill not found: " + skillId);
        }
        requirePerson(authorPersonId);

        String templateName = DepartmentService.requireText(name, "Name");
        if (courseTemplateRepository.existsBySkillIdAndNameAndIdNot(skillId, templateName, templateId)) {
            throw new AuthConflictException("Course template already exists for skill: " + skillId + "/" + templateName);
        }

        template.setSkillId(skillId);
        template.setAuthorPersonId(authorPersonId);
        template.setName(templateName);
        template.setPublicVisible(publicVisible);
        return template;
    }

    @Transactional
    public void deleteTemplate(Integer templateId) {
        CourseTemplate template = getTemplate(templateId);
        if (courseVersionRepository.findByCourseTemplateIdOrderByVersionNumberDesc(templateId).isEmpty()) {
            courseTemplateRepository.delete(template);
            return;
        }

        template.setPublicVisible(false);
    }

    @Transactional(readOnly = true)
    public List<CourseVersion> findVersions(Integer courseTemplateId) {
        return courseVersionRepository.findByCourseTemplateIdOrderByVersionNumberDesc(courseTemplateId);
    }

    @Transactional(readOnly = true)
    public CourseVersion getVersion(Integer id) {
        return courseVersionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + id));
    }

    @Transactional
    public CourseVersion createVersion(Integer courseTemplateId,
                                       int versionNumber,
                                       String title,
                                       String description,
                                       Integer createdByPersonId,
                                       boolean published,
                                       Integer publishedByPersonId,
                                       String changeNotes) {
        if (!courseTemplateRepository.existsById(courseTemplateId)) {
            throw new IllegalArgumentException("Course template not found: " + courseTemplateId);
        }
        requirePerson(createdByPersonId);
        if (published && publishedByPersonId != null) {
            requirePerson(publishedByPersonId);
        }
        int normalizedVersionNumber = Math.max(1, versionNumber);
        if (courseVersionRepository.existsByCourseTemplateIdAndVersionNumber(courseTemplateId, normalizedVersionNumber)) {
            throw new AuthConflictException("Course version already exists: " + courseTemplateId + "/" + normalizedVersionNumber);
        }

        CourseVersion version = new CourseVersion();
        version.setCourseTemplateId(courseTemplateId);
        version.setVersionNumber(normalizedVersionNumber);
        version.setTitle(DepartmentService.requireText(title, "Title"));
        version.setDescription(DepartmentService.trimToNull(description));
        version.setCreatedByPersonId(createdByPersonId);
        version.setPublished(published);
        if (published) {
            unpublishCurrentVersion(courseTemplateId);
            version.setPublishedAtUtc(Instant.now());
            version.setPublishedByPersonId(publishedByPersonIdOrCreator(publishedByPersonId, createdByPersonId));
        }
        version.setChangeNotes(DepartmentService.trimToNull(changeNotes));
        return courseVersionRepository.save(version);
    }

    @Transactional
    public CourseVersion updateVersion(Integer versionId,
                                       int versionNumber,
                                       String title,
                                       String description,
                                       Integer createdByPersonId,
                                       String changeNotes) {
        CourseVersion version = getVersion(versionId);
        requirePerson(createdByPersonId);

        int normalizedVersionNumber = Math.max(1, versionNumber);
        if (courseVersionRepository.existsByCourseTemplateIdAndVersionNumberAndIdNot(
                version.getCourseTemplateId(),
                normalizedVersionNumber,
                versionId
        )) {
            throw new AuthConflictException("Course version already exists: " + version.getCourseTemplateId() + "/" + normalizedVersionNumber);
        }

        version.setVersionNumber(normalizedVersionNumber);
        version.setTitle(DepartmentService.requireText(title, "Title"));
        version.setDescription(DepartmentService.trimToNull(description));
        version.setCreatedByPersonId(createdByPersonId);
        version.setChangeNotes(DepartmentService.trimToNull(changeNotes));
        return version;
    }

    @Transactional
    public CourseVersion publishVersion(Integer versionId, Integer publishedByPersonId) {
        CourseVersion version = courseVersionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + versionId));
        requirePerson(publishedByPersonId);

        unpublishCurrentVersion(version.getCourseTemplateId());
        version.setPublished(true);
        version.setPublishedAtUtc(Instant.now());
        version.setPublishedByPersonId(publishedByPersonId);
        return version;
    }

    @Transactional
    public CourseVersion unpublishVersion(Integer versionId) {
        CourseVersion version = courseVersionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Course version not found: " + versionId));
        version.setPublished(false);
        version.setPublishedAtUtc(null);
        version.setPublishedByPersonId(null);
        return version;
    }

    private void requirePerson(Integer personId) {
        if (personId == null || !personRepository.existsById(personId)) {
            throw new IllegalArgumentException("Person not found: " + personId);
        }
    }

    private void unpublishCurrentVersion(Integer courseTemplateId) {
        courseVersionRepository.findByCourseTemplateIdAndPublishedTrue(courseTemplateId)
                .ifPresent(existing -> {
                    existing.setPublished(false);
                    existing.setPublishedAtUtc(null);
                    existing.setPublishedByPersonId(null);
                    courseVersionRepository.flush();
                });
    }

    private static Integer publishedByPersonIdOrCreator(Integer publishedByPersonId, Integer createdByPersonId) {
        return publishedByPersonId == null ? createdByPersonId : publishedByPersonId;
    }
}
